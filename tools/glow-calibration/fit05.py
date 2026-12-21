import sys,json; sys.path.insert(0,'/home/claude/fit')
from joint2 import *
from scipy.optimize import least_squares
B=base720(); Bl=lin(B)
j=json.load(open('joint2_streak5.json')); p=np.array(j['p']); N=j['names']
sl=STREAK['05']; O=out720('05')
# local values at range 0: parameterize t, k, gain, q, L at ur=-1 directly via offsets on t2,k2,gr2,qr2,lr2
free=['t2','k2','gr2','qr2','lr2']; idx=[N.index(f) for f in free]
def full(x): q=p.copy(); q[idx]=x; return q
def res(x): return (predict(full(x),sl,B,Bl,True)-O)[::2,::2].ravel()
best=None
for t_target in [0.9,0.95,0.98]:
    # choose t2 so that t(ur=-1)=t_target, keeping t0,t1: t0 - t1 + t2 = target
    t2=t_target-(p[N.index('t0')]-p[N.index('t1')])
    for kt in [0.01,0.03,0.08]:
        k2=np.log(kt/p[N.index('k')])+p[N.index('k1')]   # k e^(-k1+k2) = kt
        x0=[t2,k2,p[N.index('gr2')],p[N.index('qr2')],p[N.index('lr2')]]
        r=least_squares(res,x0,diff_step=1e-3,max_nfev=40)
        e=float(np.sqrt(np.mean((predict(full(r.x),sl,B,Bl,True)-O)**2)))*255
        print(t_target,kt,'->',round(e,2),np.round(r.x,3),flush=True)
        if best is None or e<best[0]: best=(e,r.x)
json.dump({'x':list(map(float,best[1])),'free':free,'e':best[0]},open('fit05.json','w'))
