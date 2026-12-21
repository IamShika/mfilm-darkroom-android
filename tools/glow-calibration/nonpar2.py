import sys; sys.path.insert(0,'/home/claude/fit')
from common import *; import kfit
E=[0,1,2,3,4,6,8,11,15,20,27,36,48,64,85,113,150,200,266,354,471,627,835]
kfit.bins=lambda W:[(E[i],E[i+1]) for i in range(len(E)-1) if E[i]<W]
def down(a,f): return cv2.resize(a.astype(np.float32),(a.shape[1]//f,a.shape[0]//f),interpolation=cv2.INTER_AREA)
def feats_hats(hats=9, fine=2, sc=8):
    Bf=load('00',fine); Bfl=lin(Bf); L=Bf.max(2)
    ts=np.linspace(0,1,hats); dt=ts[1]-ts[0]; out=[]
    for t in ts:
        h=np.clip(1-np.abs(L-t)/dt,0,1)
        for c in range(3): out.append(down(h*Bfl[...,c],sc//fine))
    return out
def run(n, gm=2.4, sc=8, fine=2, rowstep=2, S=None):
    B=load('00',sc); O=load(n,sc); Bg,Og=lin(B)**(1/gm),lin(O)**(1/gm)
    G=1-(1-Og)/np.maximum(1-Bg,0.02)
    S=S or feats_hats(9,fine,sc)
    rows=np.arange(0,B.shape[0],rowstep)
    X=np.concatenate([kfit.design(s[rows]).astype(np.float32) for s in S],1)
    P=np.zeros((len(rows),B.shape[1],3),np.float32)
    for c in range(3):
        y=G[rows][...,c].ravel(); m=(Bg[rows][...,c]<0.97).ravel()
        coef,*_=np.linalg.lstsq(X[m],y[m],rcond=None); P[...,c]=(X@coef).reshape(len(rows),-1)
    Pi=srgb((1-(1-Bg[rows])*(1-np.clip(P,0,1)))**gm)
    return float(np.sqrt(np.mean((Pi-O[rows])**2))), Pi, O[rows]
if __name__=='__main__':
    for fine in [8,2,1]:
        e,_,_=run('01',fine=fine); print('fine',fine,'rmse',round(e,4))
