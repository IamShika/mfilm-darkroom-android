import sys; sys.path.insert(0,'/home/claude/fit')
from model import *
from scipy.optimize import least_squares
import json, time
STREAK={ '01':(50,50,50,0,0,50),'02':(25,50,50,0,0,50),'03':(75,50,50,0,0,50),'04':(100,50,50,0,0,50),
 '05':(50,0,50,0,0,50),'06':(50,100,50,0,0,50),'07':(50,50,0,0,0,50),'08':(50,50,100,0,0,50),
 '09':(50,50,50,-100,0,50),'10':(50,50,50,100,0,50),'11':(50,50,50,0,45,50),'12':(50,50,50,0,90,50),
 '13':(50,50,50,0,0,0),'14':(50,50,50,0,0,100)}
MOTION={f'{int(k)+14:02d}':v for k,v in STREAK.items()}
NAMES=['t0','t1','k','L0','l1','s0','s1','g0','ga','gm','q','sat','tg','tb','w0','wr','wR','wB','k1','gr','gr2']
P0=[0.792,-0.252,0.24,45,1.41,0.42,1.53,2.31,0.985,2.57,1.5,0.444,1.0,0.905,0.01,1.0,0.334,-0.252,0.0,0.0,0.0]
LO=[0,-1.5,0.01,1,0,0,0,0.05,0.2,1,0.3,0,0.5,0.5,0,-5,-3,-3,-1,-3,-3]
HI=[1.5,1.5,0.6,800,4,10,20,60,4,3.5,3,3,1.5,1.5,20,5,3,3,1,3,3]
def wfun(L,t,k):
    w=np.clip((L-(t-k))/(2*k),0,1); return w*w*(3-2*w)
def trail(S,L,angle,two,asym=0.0):
    if angle==0: return kconv_h(S,L,1,0,two,-1)   # a motion trail runs to the right of its light
    H,W=S.shape[:2]; c=(W/2,H/2)
    M=cv2.getRotationMatrix2D(c,-angle,1.0)
    # rotate onto a canvas big enough for any angle
    D=int(np.ceil(np.hypot(W,H)))
    M[0,2]+=(D-W)/2; M[1,2]+=(D-H)/2
    R=cv2.warpAffine(S.astype(np.float32),M,(D,D),flags=cv2.INTER_LINEAR,borderMode=cv2.BORDER_CONSTANT)
    g=kconv_h(R,L,1,0,two,-1)
    Mi=cv2.invertAffineTransform(M)
    return cv2.warpAffine(g.astype(np.float32),Mi,(W,H),flags=cv2.INTER_LINEAR)
def predict(p,sl,B,Bl,two=True,sc=16):
    t0,t1,k,L0,l1,s0,s1,g0,ga,gm,q,sat,tg,tb,w0,wr,wR,wB,k1,gr,gr2=p
    A,Rg,Sp,Wm,Dr,Sf=sl; f=8/sc
    ur=(Rg-50)/50; us=(Sp-50)/50
    t=t0+t1*ur; k=max(k*np.exp(k1*ur),0.01); L1=L0*np.exp(l1*us)*f; sv=(s0+s1*Sf/100)*f
    S=(wfun(B.max(2)[...,None],t,k)*Bl)**q
    g=trail(S,L1,-Dr,two)   # Lightroom's +Direction turns clockwise
    if sv>0.05: g=cv2.GaussianBlur(g.astype(np.float32),(0,0),sigmaX=0.01,sigmaY=sv) if Dr==0 else cv2.GaussianBlur(g.astype(np.float32),(0,0),sv)
    g=g+w0*np.exp(wr*ur)*S.reshape(-1,3).mean(0)
    g=(g0*np.exp(gr*ur+gr2*ur*ur)*(A/50)**ga*np.maximum(g,0))**(1/q)
    gl=(g@np.array([0.2126,0.7152,0.0722]))[...,None]; g=np.maximum(gl+(g-gl)*sat,0)
    uw=Wm/100
    g=g*np.array([np.exp(wR*uw),tg,tb*np.exp(wB*uw)])
    Bg=Bl**(1/gm); return srgb((1-(1-Bg)*(1-np.clip(g,0,1)))**gm)
def fit(sets, two, tag, sc=16, p0=P0, nfev=150):
    B=load('00',sc); Bl=lin(B); Os={n:load(n,sc) for n in sets}
    def res(p): return np.concatenate([(predict(p,sets[n],B,Bl,two,sc)-Os[n]).ravel() for n in sets])
    t=time.time()
    r=least_squares(res,p0,bounds=(LO,HI),diff_step=1e-3,x_scale='jac',max_nfev=nfev,verbose=0)
    B8=load('00',8); B8l=lin(B8); out={}
    for n in sets:
        O8=load(n,8); out[n]=round(float(np.sqrt(np.mean((predict(r.x,sets[n],B8,B8l,two,8)-O8)**2)))*255,1)
    json.dump({'p':list(map(float,r.x)),'err255':out,'names':NAMES},open(f'joint_{tag}.json','w'),indent=1)
    print(tag,'time',int(time.time()-t),'s',out,flush=True); print(dict(zip(NAMES,np.round(r.x,3))),flush=True)
    return r.x
if __name__=='__main__':
    which=sys.argv[1]
    if which=='streak': fit(STREAK, True, 'streak2')
    else:
        p0=P0
        try: p0=json.load(open('joint_streak2.json'))['p']
        except Exception: pass
        fit(MOTION, False, 'motion2', p0=p0)
