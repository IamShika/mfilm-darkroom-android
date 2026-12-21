import cv2, numpy as np
D='/home/claude/calib/'
def lin(x):  # x in 0..1 sRGB
    return np.where(x<=0.04045, x/12.92, ((x+0.055)/1.055)**2.4)
def srgb(x):
    x=np.clip(x,0,1); return np.where(x<=0.0031308, 12.92*x, 1.055*x**(1/2.4)-0.055)
_cache={}
def load(n, scale=4):
    k=(n,scale)
    if k not in _cache:
        im=cv2.imread(D+f'{n}.tif',cv2.IMREAD_UNCHANGED)[:,:,::-1].astype(np.float32)/65535
        if scale>1: im=cv2.resize(im,(im.shape[1]//scale,im.shape[0]//scale),interpolation=cv2.INTER_AREA)
        _cache[k]=im
    return _cache[k]
