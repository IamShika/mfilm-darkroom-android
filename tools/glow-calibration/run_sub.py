from fitls5 import *
import sys
p_base=np.load('p01e.npy')
B=load('00',16); Bl=lin(B); B8=load('00',8); B8l=lin(B8)
def fit(n, free, two=True, dirsign=1):
    O=load(n,16); O8=load(n,8)
    idx=[NAMES.index(f) for f in free]
    def full(x): p=p_base.copy(); p[idx]=x; return p
    res=lambda x:(predict(full(x),B,Bl,two,16,dirsign)-O).ravel()
    lo=[LO[i] for i in idx]; hi=[HI[i] for i in idx]
    r=least_squares(res,p_base[idx],bounds=(lo,hi),diff_step=1e-3,x_scale='jac',max_nfev=200)
    e8=np.sqrt(np.mean((predict(full(r.x),B8,B8l,two,8,dirsign)-O8)**2))
    base8=np.sqrt(np.mean((B8-O8)**2))
    print(n,'rmse8 %.4f (no-glow %.4f)'%(e8,base8), dict(zip(free,np.round(r.x,3))))
    return full(r.x)
if __name__=='__main__':
    for n,free in [('02',['gain','q']),('03',['gain','q']),('04',['gain','q']),('05',['t','k','gain']),('06',['t','k','gain']),('07',['L1','L2','w2','gain']),('08',['L1','L2','w2','gain']),('13',['sv']),('14',['sv'])]:
        fit(n,free)
