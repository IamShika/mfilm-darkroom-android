import sys; sys.path.insert(0,'/home/claude/fit')
from common import *
from model import kconv_h
from scipy.optimize import least_squares
import json, time
from joint import STREAK, MOTION
W,H=720,480
NAMES=['t0','t1','k','k1','L0','l1','s0','s1','g0','ga','gr','gr2','gm','q','sat','tg','tb','wR','wB','lr','qr','t2','k2','qr2','lr2','satr','gmr','cf']
def base720():
    im=cv2.imread(D+'00.tif',cv2.IMREAD_UNCHANGED)
    im=cv2.resize(im,(W,H),interpolation=cv2.INTER_AREA)
    b=(im/257+0.5).astype(np.uint8)[:,:,::-1]   # the app's 8-bit print
    return b.astype(np.float32)/255
def out720(n):
    im=cv2.imread(D+f'{n}.tif',cv2.IMREAD_UNCHANGED)
    return (cv2.resize(im,(W,H),interpolation=cv2.INTER_AREA)[:,:,::-1]/65535.0).astype(np.float32)
def trail(S,L,angle,two):
    if angle==0: return kconv_h(S,L,1,0,two,-1)
    c=(W/2,H/2); M=cv2.getRotationMatrix2D(c,-angle,1.0)
    Dd=int(np.ceil(np.hypot(W,H))); M[0,2]+=(Dd-W)/2; M[1,2]+=(Dd-H)/2
    R=cv2.warpAffine(S.astype(np.float32),M,(Dd,Dd),flags=cv2.INTER_LINEAR)
    g=kconv_h(R,L,1,0,two,-1)
    return cv2.warpAffine(g.astype(np.float32),cv2.invertAffineTransform(M),(W,H),flags=cv2.INTER_LINEAR)
def predict(p,sl,B,Bl,two):
    t0,t1,k,k1,L0,l1,s0,s1,g0,ga,gr,gr2,gm,q,sat,tg,tb,wR,wB,lr,qr,t2,k2,qr2,lr2,satr,gmr,cf=p
    sat=sat*np.exp(satr*((sl[1]-50)/50)); gm=gm*np.exp(gmr*((sl[1]-50)/50))
    A,Rg,Sp,Wm,Dr,Sf=sl; px=W/648
    ur=(Rg-50)/50; us=(Sp-50)/50
    t=t0+t1*ur+t2*ur*ur; kk=max(k*np.exp(k1*ur+k2*ur*ur),0.01); qq=q*np.exp(qr*ur+qr2*ur*ur)
    w=np.clip((B.max(2)[...,None]-(t-kk))/(2*kk),0,1); w=w*w*(3-2*w)
    S=(w*Bl)**qq
    L=L0*np.exp(l1*us+lr*ur+lr2*ur*ur)*px
    g=trail(S,L,-Dr,two)   # -Dr: cv2 angle is counter-clockwise; Lightroom's +Direction is clockwise
    sv=(s0+s1*Sf/100)*px
    if sv>0.05: g=cf*g+(1-cf)*cv2.GaussianBlur(g.astype(np.float32),(0,0),sigmaX=(0.01 if Dr==0 else sv),sigmaY=sv)
    g=(g0*np.exp(gr*ur+gr2*ur*ur)*(A/50)**ga*np.maximum(g,0))**(1/qq)
    gl=(g@np.array([0.2126,0.7152,0.0722],np.float32))[...,None]; g=np.maximum(gl+(g-gl)*sat,0)
    uw=Wm/100; g=g*np.array([np.exp(wR*uw),tg,tb*np.exp(wB*uw)],np.float32)
    Bg=Bl**(1/gm); O=(1-(1-Bg)*(1-np.clip(g,0,1)))**gm
    return srgb(O)
def fit(sets,two,tag,p0,nfev=60):
    B=base720(); Bl=lin(B); Os={n:out720(n) for n in sets}
    rows=np.arange(0,H,3); cols=np.arange(0,W,2)
    wt={n:(2.0 if sets[n][1] in (0,100) else 1.0) for n in sets}
    def res(p): return np.concatenate([wt[n]*(predict(p,sets[n],B,Bl,two)-Os[n])[rows][:,cols].ravel() for n in sets])
    LO=[0,-2,0.01,-3,1,0,0,0,0.05,0.2,-5,-5,1,0.2,0,0.5,0.5,-3,-3,-2,-2,-1,-4,-2,-2,-2,-0.5,0]
    HI=[1.5,2,0.6,3,800,4,10,20,60,4,5,5,3.5,3,3,1.5,1.5,3,3,2,2,1,4,2,2,2,0.5,1]
    t=time.time()
    r=least_squares(res,p0,bounds=(LO,HI),diff_step=1e-3,x_scale='jac',max_nfev=nfev)
    out={n:round(float(np.sqrt(np.mean((predict(r.x,sets[n],B,Bl,two)-Os[n])**2)))*255,1) for n in sets}
    json.dump({'p':list(map(float,r.x)),'err255':out,'names':NAMES},open(f'joint2_{tag}.json','w'),indent=1)
    print(tag,int(time.time()-t),'s',out,flush=True)
    print(dict(zip(NAMES,np.round(r.x,4))),flush=True)
def from_v2(tag):
    j=json.load(open(f'joint2_{tag}.json')); d=dict(zip(j['names'],j['p']))
    return [d.get(n,0.0) for n in NAMES]
def from_v1(tag):
    d=dict(zip(json.load(open(f'joint_{tag}.json'))['names'],json.load(open(f'joint_{tag}.json'))['p']))
    return [d[n] if n in d else 0.0 for n in NAMES]
if __name__=='__main__':
    which=sys.argv[1]
    if which=='streak': fit(STREAK,True,'streak5',from_v2('streak4'))
    else: fit(MOTION,False,'motion3',from_v2('motion'))
