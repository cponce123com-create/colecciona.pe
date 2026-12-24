#!/usr/bin/env python3
"""Entrena app/src/main/assets/coin_model.bin a partir de las imágenes del catálogo.

Uso (Linux o macOS con gcc):  pip install -r requirements.txt && python entrenar.py
Al agregar una moneda al catálogo hay que volver a ejecutarlo: el modelo guarda la lista de diseños.
Las fotos reales de eval/ solo se usan para comprobar, nunca para entrenar.
"""
import ctypes, glob, os, struct, subprocess, sys, tempfile
from multiprocessing import Pool
from pathlib import Path
import cv2
import numpy as np

AQUI=Path(__file__).resolve().parent; RAIZ=AQUI.parents[1]
R=str(RAIZ/'app/src/main/res/drawable-nodpi')+'/'
SALIDA=RAIZ/'app/src/main/assets/coin_model.bin'

def compilar():
    so=Path(tempfile.gettempdir())/f'relieve-{os.getuid()}.so'
    if not so.exists() or so.stat().st_mtime<(AQUI/'relieve.c').stat().st_mtime:
        tmp=so.with_suffix(f'.{os.getpid()}'); subprocess.check_call(['gcc','-O3','-ffast-math','-shared','-fPIC',str(AQUI/'relieve.c'),'-o',str(tmp),'-lm']); tmp.replace(so)
    return so

# --- Catálogo: recorta cada moneda de su lámina -----------------------------------------
def circ(g):
    """circulo de la moneda en imagen con fondo blanco"""
    m=(g<245).astype(np.uint8); n,l,s,_=cv2.connectedComponentsWithStats(m)
    i=1+np.argmax(s[1:,4]); x,y,w,h=s[i][:4]; return x,y,w,h
def refs():
    out={}; obv={}
    for f in sorted(glob.glob(R+'pair_*.webp')):
        im=cv2.imread(f,cv2.IMREAD_UNCHANGED)
        if im.shape[2]==4:
            a=im[...,3:]/255.; im=(im[...,:3]*a+255*(1-a)).astype(np.uint8)
        g=cv2.cvtColor(im,cv2.COLOR_BGR2GRAY); id=os.path.basename(f)[5:-5].replace('_','-')
        W=g.shape[1]//2; H=g.shape[0]
        for d,o in ((out,0),(obv,W)):
            h=g[:min(H,W+6),o:o+W]; x,y,w,hh=circ(h); s=max(w,hh) if abs(w-hh)<20 else min(w,hh)
            s=min(w,hh) if abs(w-hh)>8 else (w+hh)//2
            d[id]=h[y:y+s,x:x+s]
    fa=cv2.cvtColor(cv2.imread(R+'fauna_referencias.webp'),cv2.COLOR_BGR2GRAY)
    B=[(54,124),(337,126),(615,126),(890,126),(68,449),(350,449),(622,449),(894,449),(336,758),(622,758)]
    for i,(x,y) in enumerate(B):
        h=fa[y-6:y+258,x-8:x+262]; a,b,w,hh=circ(h); s=(w+hh)//2; out[f'fau-{i+1:02d}']=h[b:b+s,a:a+s]
    mu=cv2.cvtColor(cv2.imread(R+'bcrp_mujeres.jpg'),cv2.COLOR_BGR2GRAY)
    for i in range(3): out[f'muj-{i+1:02d}']=mu[:,i*220:i*220+220]
    return out,obv

def cat():
    r,o=refs(); mu=cv2.cvtColor(cv2.imread(R+'bcrp_mujeres.jpg'),cv2.COLOR_BGR2GRAY)
    for i in range(3):
        t=mu[:,i*220:i*220+220]; g=cv2.medianBlur(t,5)
        c=cv2.HoughCircles(g,cv2.HOUGH_GRADIENT,1,300,param1=120,param2=20,minRadius=85,maxRadius=112)
        x,y,q=c[0][0]; x,y,q=int(x),int(y),int(q); t=cv2.copyMakeBorder(t,20,20,20,20,cv2.BORDER_REPLICATE); r[f'muj-{i+1:02d}']=t[y+20-q:y+20+q,x+20-q:x+20+q]
    return r,o

# --- Simulador de foto real: luz lateral, giro, rayones, brillo, desenfoque y ruido -----
def real(): return {'con-07':cv2.imread(str(RAIZ/'eval')+'/con-07/luna-pizarro-captura-usuario-01.png',0)[4:404,6:402],'fau-07':cv2.imread(str(RAIZ/'eval')+'/fau-07/suri-captura-usuario-01.png',0)[4:404,2:402]}
def sim(ref,rng,hard=1.,rot=None,geo=True):
    S=240; g=cv2.resize(ref,(S,S),interpolation=cv2.INTER_AREA).astype(np.float32)
    h=cv2.GaussianBlur(g,(0,0),rng.uniform(1.,2.2)); a=rng.uniform(0,2*np.pi)
    d=cv2.Sobel(h,5,1,0)/8*np.cos(a)+cv2.Sobel(h,5,0,1)/8*np.sin(a)
    tex=g-cv2.GaussianBlur(g,(0,0),5)
    out=150+d*rng.uniform(1.5,3.5)+tex*rng.uniform(-.1,.3)
    yy,xx=np.mgrid[0:S,0:S]/S-.5; b=rng.uniform(0,2*np.pi); out+=rng.uniform(0,90)*(xx*np.cos(b)+yy*np.sin(b))
    for _ in range(rng.integers(0,int(25*hard)+1)):
        p=rng.integers(0,S,2); q=p+rng.integers(-60,60,2); l=np.zeros((S,S),np.float32); cv2.line(l,tuple(map(int,p)),tuple(map(int,q)),1,1,cv2.LINE_AA); out+=l*rng.uniform(-35,35)
    if rng.random()<.5: # brillo
        c=rng.uniform(-.35,.35,2); out+=rng.uniform(20,80)*np.exp(-((xx-c[0])**2+(yy-c[1])**2)/.02)
    R_=np.hypot(xx,yy); bg=rng.uniform(20,230); out=np.where(R_<.5,out,bg)
    ang=rng.uniform(0,360) if rot is None else rot
    if not geo:
        M=cv2.getRotationMatrix2D((S/2-.5,S/2-.5),ang,1); return np.clip(cv2.warpAffine(out.astype(np.float32),M,(S,S),borderMode=cv2.BORDER_REPLICATE),0,255)
    M=cv2.getRotationMatrix2D((S/2,S/2),ang,rng.uniform(.94,1.05)); M[:,2]+=rng.uniform(-.03,.03,2)*S
    t=np.eye(3); t[2,:2]=rng.uniform(-.0005,.0005,2)*hard
    out=cv2.warpPerspective(out,t@np.vstack([M,[0,0,1]]),(S,S),borderValue=bg)
    out=cv2.GaussianBlur(out,(0,0),rng.uniform(.5,1.8*hard)); out+=rng.normal(0,rng.uniform(1,7),out.shape)
    return np.clip(out,0,255).astype(np.uint8)

# --- Descriptor de relieve (en C) -------------------------------------------------------
L=ctypes.CDLL(str(compilar())); F=ctypes.c_float; fp=np.ctypeslib.ndpointer(np.float32,flags='C'); up=np.ctypeslib.ndpointer(np.uint8,flags='C')
L.fields.argtypes=[up,ctypes.c_int,ctypes.c_int,F,F,F,fp]; L.descs.argtypes=[fp,ctypes.c_int,fp,ctypes.c_int,fp]; D=1152
def fields(g,cx=None,cy=None,r=None):
    g=np.ascontiguousarray(g); h,w=g.shape
    if r is None: cx,cy,r=w/2,h/2,(w+h)/4
    o=np.empty((9216,4),np.float32); n=L.fields(g,w,h,cx,cy,r,o); return o[:n].copy()
def descs(f,p):
    p=np.ascontiguousarray(p,np.float32); o=np.empty((len(p),D),np.float32); L.descs(f,len(f),p,len(p),o); return o
def grid(step=6): 
    a=np.deg2rad(np.arange(0,360,step)); z=np.zeros((len(a),4),np.float32); z[:,0]=a; z[:,1]=1; return z

r,o=cat(); ids=list(r); IDS=ids+['anverso']; G=grid()
def one(a):
    k,seed,n=a; g=np.random.default_rng(seed); src=r[k] if k in r else o[k[4:]]; X=[]
    for _ in range(n):
        s=sim(src,g,g.uniform(.4,1.1),rot=g.uniform(-4,4)); 
        if g.random()<.12: s=cv2.GaussianBlur(cv2.resize(src,(240,240)),(0,0),g.uniform(.5,2.5))   # estilo catalogo
        if g.random()<.3: s=cv2.createCLAHE(3,(4,4)).apply(s)
        f=fields(s); X.append(descs(f,[[0,1,0,0]])[0])
    return k,np.array(X)

# --- Análisis discriminante regularizado ------------------------------------------------
def fit(X,y,keep,reg=4.,dims=None):
    cl=[c for c in range(len(IDS)) if c in keep]; mu=np.stack([X[y==i].mean(0) for i in cl]); s=np.isin(y,cl); mm=np.zeros((len(IDS),D),np.float32); mm[cl]=mu
    W=X[s]-mm[y[s]]; Sw=W.T@W/s.sum(); m=mu.mean(0); A=Sw+np.eye(D)*np.trace(Sw)/D*reg; w,V=np.linalg.eigh(A); Wh=V@np.diag(w**-.5)@V.T
    u,q,vt=np.linalg.svd((mu-m)@Wh,full_matrices=False); pr=(Wh@vt[:dims or len(cl)-1].T).astype(np.float32); c=(mu-m)@pr; c/=np.linalg.norm(c,axis=1,keepdims=True)
    return dict(m=m.astype(np.float32),p=pr,c=c.astype(np.float32),ids=[IDS[i] for i in cl])
ST=np.array([[np.deg2rad(3),0,0,0],[-np.deg2rad(3),0,0,0],[0,.05,0,0],[0,-.05,0,0],[0,0,.05,0],[0,0,-.05,0],[0,0,0,.05],[0,0,0,-.05]],np.float32)
def scores(M,Q): q=(Q-M['m'])@M['p']; q/=np.linalg.norm(q,axis=1,keepdims=True)+1e-9; return q@M['c'].T
def rank(M,g,c=None,full=False):
    f=fields(g,*c) if c is not None else fields(g); z=scores(M,descs(f,G)); best=z.max(0).copy(); mx=z.max(1); used=[]
    for i in np.argsort(-mx):
        if any(min(abs(i-j),60-abs(i-j))<3 for j in used): continue
        used.append(i); p=G[i].copy(); cur=mx[i]
        for it in range(3):
            P=p+ST; zz=scores(M,descs(f,P)); best=np.maximum(best,zz.max(0)); k=zz.max(1).argmax()
            if zz[k].max()<=cur: break
            cur=zz[k].max(); p=P[k]
        if len(used)==3: break
    q=np.argsort(-best); return [(M['ids'][i],float(best[i])) for i in q]

def exportar(M_):
    n,d=M_['c'].shape
    with open(SALIDA,'wb') as f:
        f.write(struct.pack('>4i',1,n,d,D))
        for i in M_['ids']: b=i.encode(); f.write(struct.pack('>H',len(b))+b)
        for a in(M_['m'],M_['p'],M_['c']): f.write(np.ascontiguousarray(a).astype('>f4').tobytes())

def main():
    n=int(sys.argv[1]) if len(sys.argv)>1 else 400
    ob=[k for k in o if k[:3] in('rop','con','rec','cer')]
    jobs=[(k,1000+i,n) for i,k in enumerate(ids)]+[('anv-'+k,5000+i,n//8+1) for i,k in enumerate(ob)]
    with Pool() as p: res=p.map(one,jobs,chunksize=2)
    X=np.concatenate([a for _,a in res]); y=np.concatenate([[IDS.index(k) if k in ids else len(ids)]*len(a) for k,a in res])
    M_=fit(X,y,set(range(len(IDS)))); exportar(M_)
    sol=[i for i,k in enumerate(M_['ids']) if k[:3] not in('bic','pla')]; MS=dict(M_,c=M_['c'][sol],ids=[M_['ids'][i] for i in sol])
    for k,g in real().items(): print('foto real',k,[(a,round(b,2)) for a,b in rank(MS,g)[:3]])
    g=np.random.default_rng(177); T=[]
    for _ in range(600): k=MS['ids'][g.integers(len(sol)-1)]; q=rank(MS,sim(r[k],g)); T.append((q[0][0]==k,q[0][1]>=.68 and q[0][1]-q[1][1]>=.08))
    T=np.array(T); print('simuladas: primera %.3f, seguras %.3f, error entre seguras %.4f'%(T[:,0].mean(),T[:,1].mean(),1-T[T[:,1],0].mean()))

if __name__=='__main__': main()
