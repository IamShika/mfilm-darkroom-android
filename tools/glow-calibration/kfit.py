import sys; sys.path.insert(0,'.')
from common import *
# log-spaced distance bins (in px at the working scale) for a symmetric 1-D horizontal kernel
def bins(W):
    e=[0,1,2,3,4,6,8,11,15,20,27,36,48,64,85,113,150,200,266,354,471,627,835,1112,1500]
    return [(e[i],e[i+1]) for i in range(len(e)-1) if e[i]<W]
def boxsum_h(S,a,b,side):
    # sum of S over x-b..x-a (side=+1: sources to the right: x+a..x+b-1) ; S HxW
    H,W=S.shape; c=np.concatenate([np.zeros((H,1)),np.cumsum(S,1)],1)
    x=np.arange(W)
    if side>0: lo=np.clip(x+a,0,W); hi=np.clip(x+b,0,W)
    else: lo=np.clip(x-b+1,0,W); hi=np.clip(x-a+1,0,W)
    return c[:,hi]-c[:,lo]
def design(S,sym=True):
    H,W=S.shape; cols=[]
    for a,b in bins(W):
        if sym:
            if a==0: cols.append(S + boxsum_h(S,1,b,1)+boxsum_h(S,1,b,-1) if b>1 else S)
            else: cols.append(boxsum_h(S,a,b,1)+boxsum_h(S,a,b,-1))
        else:
            cols.append(boxsum_h(S,a,b,1)); cols.append(boxsum_h(S,a,b,-1))
    return np.stack([c.ravel() for c in cols],1)
