import sys; sys.path.insert(0,'/home/claude/fit')
from common import *
import numpy as np
def kconv_h(S, L1, L2, w2, two_sided=True, dirsign=1):
    """rows convolved with K(d)=exp(-|d|/L1)+w2*exp(-|d|/L2) (two-sided) or one-sided toward -x"""
    H,W=S.shape[:2]; n=2*W
    d=np.arange(n); d=np.where(d<W, d, d-n)   # signed offsets
    K=np.exp(-np.abs(d)/max(L1,1e-3))+w2*np.exp(-np.abs(d)/max(L2,1e-3))
    if not two_sided:
        # output at x gathers sources at x + d for d>=0  -> trail runs to the left of a light
        K=np.where(dirsign*d<=0, K, 0)
    K=K/K.sum()
    F=np.fft.rfft(K)
    pad=np.zeros((H,n)+S.shape[2:],S.dtype); pad[:,:W]=S
    out=np.fft.irfft(np.fft.rfft(pad,axis=1)*(F[None,:,None] if S.ndim==3 else F[None,:]),n=n,axis=1)[:,:W]
    return out
