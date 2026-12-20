import sys; sys.path.insert(0,'/home/claude/fit')
from model import *
from scipy.optimize import least_squares
NAMES=['t','k','L1','sv','gain','gm','q','sat','tg','tb','wg','L2','w2']
def wfun(L,t,k):
    w=np.clip((L-(t-k))/(2*k),0,1); return w*w*(3-2*w)
_src={}
def source(B,Bl,t,k,q,sc,fine=2):
    # source made at fine scale, then averaged down (textures threshold before they average)
    Bf=load('00',fine); Bfl=lin(Bf); L=Bf.max(2)[...,None]
    S=(wfun(L,t,k)*Bfl)**q
    f=sc//fine
    return cv2.resize(S.astype(np.float32),(S.shape[1]//f,S.shape[0]//f),interpolation=cv2.INTER_AREA)
def glow(p,B,Bl,two=True,sc=8,dirsign=1):
    t,k,L1,sv,gain,gm,q,sat,tg,tb,wg,L2,w2=p
    f=8/sc
    S=source(B,Bl,t,k,q,sc)
    g=kconv_h(S,L1*f,L2*f,w2,two,dirsign)
    if sv*f>0.05: g=cv2.GaussianBlur(g.astype(np.float32),(0,0),sigmaX=0.01,sigmaY=sv*f)
    g=g+wg*S.reshape(-1,3).mean(0)
    g=(gain*np.maximum(g,0))**(1/q)
    gl=(g@np.array([0.2126,0.7152,0.0722]))[...,None]; g=np.maximum(gl+(g-gl)*sat,0)
    return g*np.array([1,tg,tb])
def compose(g,Bl,gm):
    Bg=Bl**(1/gm); return srgb((1-(1-Bg)*(1-np.clip(g,0,1)))**gm)
def predict(p,B,Bl,two=True,sc=8,dirsign=1):
    return compose(glow(p,B,Bl,two,sc,dirsign),Bl,p[5])
LO=[0,0.01,1,0,0.05,1,0.3,0,0.3,0.3,0,1,0]; HI=[1.5,0.6,800,10,60,3,3,3,1.5,1.5,20,3000,10]
