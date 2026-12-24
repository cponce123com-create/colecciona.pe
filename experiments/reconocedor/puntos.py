"""Segunda etapa: puntos distintivos de cada moneda y certeza calibrada. Lo llama entrenar.py."""
import ctypes, struct
from multiprocessing import Pool
import cv2
import numpy as np
from scipy.optimize import minimize
from entrenar import D, F, G, IDS, cat, compilar, descs, fields, fp, ids, o, r, real, scores, sim, ST, up

# --- Simulador de foto de celular: luz lateral, contorno oscuro, desgaste, manchas y desenfoque ---
def rough(ref,g):
    """moneda vista con camara de celular: mezcla de luz lateral, contorno oscuro, desgaste, manchas"""
    S=260; a0=cv2.resize(ref,(S,S),interpolation=cv2.INTER_AREA).astype(np.float32)
    h=cv2.GaussianBlur(a0,(0,0),g.uniform(.8,2.4)); an=g.uniform(0,2*np.pi)
    gx=cv2.Sobel(h,5,1,0)/8; gy=cv2.Sobel(h,5,0,1)/8; d=gx*np.cos(an)+gy*np.sin(an); m=np.hypot(gx,gy)
    tex=a0-cv2.GaussianBlur(a0,(0,0),g.uniform(3,8)); wear=np.clip(cv2.GaussianBlur(g.normal(0,1,(S,S)).astype(np.float32),(0,0),25)*30+1,.25,1.3)
    out=(d*g.uniform(.6,3.2)-m*g.uniform(-.6,1.6)+tex*g.uniform(-.1,.45))*wear+g.uniform(90,190)
    yy,xx=np.mgrid[0:S,0:S]/S-.5; b=g.uniform(0,2*np.pi); out+=g.uniform(0,110)*(xx*np.cos(b)+yy*np.sin(b))
    out+=cv2.GaussianBlur(g.normal(0,1,(S,S)).astype(np.float32),(0,0),6)*6*g.uniform(0,14)
    for _ in range(g.integers(0,30)):
        p=g.integers(0,S,2); q=p+g.integers(-50,50,2); l=np.zeros((S,S),np.float32); cv2.line(l,tuple(map(int,p)),tuple(map(int,q)),1,1,cv2.LINE_AA); out+=l*g.uniform(-30,30)
    for _ in range(g.integers(0,3)):
        c=g.uniform(-.35,.35,2); out+=g.uniform(20,110)*np.exp(-((xx-c[0])**2+(yy-c[1])**2)/g.uniform(.004,.03))
    bg=g.uniform(10,230); R_=np.hypot(xx,yy); out=np.where(R_<.497,out,bg)
    M=cv2.getRotationMatrix2D((S/2,S/2),g.uniform(0,360),g.uniform(.95,1.04)); M[:,2]+=g.uniform(-.02,.02,2)*S; t=np.eye(3); t[2,:2]=g.uniform(-.0004,.0004,2)
    out=cv2.warpPerspective(np.clip(out,0,255).astype(np.float32),t@np.vstack([M,[0,0,1]]),(S,S),borderValue=bg)
    out=cv2.GaussianBlur(out,(0,0),g.uniform(.5,2.6)); out+=g.normal(0,g.uniform(1,8),out.shape); return np.clip(out,0,255).astype(np.uint8)
def shots(n=60,seed=5):
    g=np.random.default_rng(seed); V=[]
    for k,im in real().items():
        for _ in range(n):
            s=g.uniform(.4,.75); h=im.shape[0]; M=cv2.getRotationMatrix2D((im.shape[1]/2,h/2),g.uniform(0,360),1); t=cv2.warpAffine(im,M,(im.shape[1],h),borderMode=1); t=cv2.resize(t,None,fx=s,fy=s,interpolation=cv2.INTER_AREA); t=cv2.GaussianBlur(t,(0,0),g.uniform(.3,2.2)).astype(np.float32)
            t=(t-128)*g.uniform(.5,1.1)+g.uniform(90,160)+np.linspace(-1,1,t.shape[1])[None]*g.uniform(-40,40); t=np.clip(t+g.normal(0,g.uniform(1,6),t.shape),0,255).astype(np.uint8); n_=t.shape[0]
            V.append((k,t,(t.shape[1]/2+g.uniform(-.02,.02)*n_,n_/2+g.uniform(-.02,.02)*n_,n_/2*g.uniform(.97,1.03))))
    return V
SOL=[k for k in ids if k[:3] not in('bic','pla')]
def sub(M): 
    s=[i for i,k in enumerate(M['ids']) if k[:3] not in('bic','pla')]; return dict(M,c=M['c'][s],ids=[M['ids'][i] for i in s])

# --- Descriptores locales (en C) -------------------------------------------------------------------
LL=ctypes.CDLL(str(compilar('puntos'))); LL.local.argtypes=[up,ctypes.c_int,ctypes.c_int]+[F]*7+[fp,fp]; GN=33; NP=GN*GN
gx_,gy_=np.meshgrid(np.arange(GN),np.arange(GN)); PX=(16+4*gx_.ravel()+.5)/80-1; PY=(16+4*gy_.ravel()+.5)/80-1; RAD=np.hypot(PX,PY)
def local(g,c,p):
    g=np.ascontiguousarray(g); h,w=g.shape; o=np.empty((NP,72),np.float32); e=np.empty(NP,np.float32)
    if c is None: c=(w/2,h/2,(w+h)/4)
    LL.local(g,w,h,*map(float,c),*map(float,p),o,e); return o,e
def rankp(M,g,c=None):
    """como rank, pero recuerda la mejor pose de cada diseno"""
    f=fields(g,*c) if c is not None else fields(g); Z=scores(M,descs(f,G)); best=Z.max(0).copy(); pose=G[Z.argmax(0)].copy(); mx=Z.max(1); used=[]
    for i in np.argsort(-mx):
        if any(min(abs(i-j),60-abs(i-j))<3 for j in used): continue
        used.append(i); p=G[i].copy(); cur=mx[i]
        for it in range(3):
            P=p+ST; zz=scores(M,descs(f,P)); k=zz.argmax(0); v=zz.max(0); up_=v>best; best[up_]=v[up_]; pose[up_]=P[k[up_]]; b=zz.max(1).argmax()
            if zz[b].max()<=cur: break
            cur=zz[b].max(); p=P[b]
        if len(used)==3: break
    q=np.argsort(-best); return [(M['ids'][i],float(best[i]),pose[i]) for i in q]

def rough0(src,g):
    class W:                       # mismo simulador sin giro
        def __init__(s): s.first=True
        def __getattr__(s,n): return getattr(g,n)
        def uniform(s,a=0,b=1,size=None):
            if a==0 and b==360: return 0.
            return g.uniform(a,b,size)
    return rough(src,W())
def aprender(a):
    k,seed,n=a; g=np.random.default_rng(seed); src=r[k] if k in r else o[k[4:]]; S=np.zeros((NP,72)); keep=[]
    for i in range(n):
        im=rough0(src,g) if g.random()<.6 else sim(src,g,g.uniform(.4,1.1),rot=0)
        l,_=local(im,None,(np.deg2rad(g.uniform(-2.5,2.5)),g.uniform(.98,1.02),g.uniform(-.015,.015),g.uniform(-.015,.015))); S+=l
        if i<40 and k in r or i<2: keep.append(l.astype(np.float16))
    return k,S/n,np.array(keep)

# --- Eleccion de puntos: se ven siempre en su moneda y casi nunca en las demas ----------------------
OFF=[(a,b) for a in range(-2,3) for b in range(-2,3)]
class Pts:
    def __init__(s,z,K=64):
        s.T,keep=z; s.mu=s.T.mean(0); C=s.T-s.mu; s.C=C/(np.linalg.norm(C,axis=2,keepdims=True)+1e-6)
        n=len(s.T); s.pts=[];s.tau=[];s.rate=[]
        Q=keep-s.mu; Q/=np.linalg.norm(Q,axis=3,keepdims=True)+1e-6      # n,40,NP,72
        s.Q=Q
        def resp(q,k,P):  # q: m,NP,72 -> m,len(P) maximo en vecindad
            best=np.full((len(q),len(P)),-1.,np.float32)
            for a,b in OFF:
                P2=np.clip(P//GN+a,0,GN-1)*GN+np.clip(P%GN+b,0,GN-1); best=np.maximum(best,np.einsum('mpd,pd->mp',q[:,P2],s.C[k][P]))
            return best
        s.resp=resp
        inside=np.where(RAD<.84)[0]
        for k in range(n):
            own=resp(Q[k],k,inside); oth=np.concatenate([resp(Q[j][:5],k,inside) for j in range(n) if j!=k])
            tau=np.maximum(np.percentile(oth,95,axis=0),.2); hit=(own>tau).mean(0); val=hit-(oth>tau).mean(0)
            ch=[]
            for i in np.argsort(-val):
                p=inside[i]
                if all(abs(p//GN-c//GN)+abs(p%GN-c%GN)>=3 for c,_ in ch): ch.append((p,i))
                if len(ch)==K: break
            s.pts.append(np.array([c for c,_ in ch])); s.tau.append(tau[[i for _,i in ch]]); s.rate.append(hit[[i for _,i in ch]])
    def check(s,l,k):
        """(aciertos geometricamente coherentes)/K para el diseno k; l: descriptores locales"""
        q=l-s.mu; q/=np.linalg.norm(q,axis=1,keepdims=True)+1e-6; P=s.pts[k]; S=np.stack([ (q[np.clip(P//GN+a,0,GN-1)*GN+np.clip(P%GN+b,0,GN-1)]*s.C[k][P]).sum(1) for a,b in OFF]); j=S.argmax(0); v=S.max(0); h=v>s.tau[k]
        if h.sum()<4: return h.sum()/len(P),v.mean(),h
        d=np.array([OFF[i] for i in j],float)[:, ::-1]; xy=np.stack([PX[P],PY[P]],1); A=np.zeros((2*len(P),4)); A[0::2]=np.c_[xy[:,0],-xy[:,1],np.ones(len(P)),np.zeros(len(P))]; A[1::2]=np.c_[xy[:,1],xy[:,0],np.zeros(len(P)),np.ones(len(P))]
        ok=h.copy()
        for _ in range(3):
            w=np.repeat(ok,2)
            if ok.sum()<4: break
            t=np.linalg.lstsq(A[w],d.ravel()[w],rcond=None)[0]; e=np.hypot(*(A@t-d.ravel()).reshape(-1,2).T); ok=h&(e<1.5)
        return ok.sum()/len(P),v.mean(),ok

# --- Certeza: junta parecido general y puntos; 0 equivale a "no es ninguna del catalogo" -------------
MS=P=None
def init(m,p):
    global MS,P
    MS,P=m,p
def feats(a):
    kind,k,seed=a; g=np.random.default_rng(seed)
    if kind=='real': im,c=k[1],k[2]; k=k[0]
    elif kind=='rough': im,c=rough(r[k],g),None
    elif kind=='sim': im,c=sim(r[k],g,hard=1.2),None
    elif kind=='anv': s=list(o); im,c=(rough if g.random()<.5 else sim)(o[s[g.integers(len(s))]],g),None; k='anverso'
    q=rankp(MS,im,c)[:7]; R=[]
    for a_,s,p in q: l,_=local(im,c,p); f_,m,_h=P.check(l,IDS.index(a_)); R.append((a_,s,f_,m))
    return k,R
def arr(D,drop=False,n=6):
    A=[];Y=[]
    for k,R in D:
        if drop: R=[x for x in R if x[0]!=k]
        R=R[:n]; F_=np.array([x[1:] for x in R]+[[0,0,0]]*(n-len(R))); A.append(F_); ids_=[x[0] for x in R]; Y.append(ids_.index(k) if k in ids_ else n)
    return np.array(A),np.array(Y)
def logp(w,A):
    L=A@w[:3]+w[3]*A[:,:,1]**2; L=np.concatenate([L,np.full((len(A),1),w[4])],1); L-=L.max(1,keepdims=True); return L-np.log(np.exp(L).sum(1,keepdims=True))

def frames(im,g,n=6):
    out=[]; h,w=im.shape
    for _ in range(n):
        M=cv2.getRotationMatrix2D((w/2,h/2),g.uniform(-4,4),g.uniform(.96,1.02)); M[:,2]+=g.uniform(-.015,.015,2)*w; t=cv2.warpAffine(im,M,(w,h),borderMode=1).astype(np.float32); t=cv2.GaussianBlur(t,(0,0),g.uniform(.3,1.2)); out.append(np.clip(t*g.uniform(.9,1.1)+np.linspace(-1,1,w)[None]*g.uniform(-15,15)+g.normal(0,g.uniform(1,5),t.shape),0,255).astype(np.uint8))
    return out
def job(a):
    kind,k,seed=a; g=np.random.default_rng(seed); im=k[1] if kind=='real' else (rough if kind=='rough' else sim)(r[k],g); kk=k[0] if kind=='real' else k; R=[]
    for t in frames(im,g): R.append([(a_,s)+tuple(P.check(local(t,None,p)[0],IDS.index(a_))[:2]) for a_,s,p in rankp(MS,t)[:7]])
    return kk,R
def camara(w,R,sin=None):
    """Igual que EvidenceAccumulator: suma con olvido lo visto en varias tomas."""
    acc={}; piso=0.; sal=[]
    for f_ in R:
        L={x[0]:w[0]*x[1]+w[1]*x[2]+w[2]*x[3]+w[3]*x[2]**2-w[4] for x in [x for x in f_ if x[0]!=sin][:6]}
        for k in set(acc)|set(L): acc[k]=.9*acc.get(k,piso)+.7*max(L.get(k,-6.),-6.)
        piso=.9*piso-4.2; ks=list(acc); v=np.array([acc[k] for k in ks]+[0.]); v=np.exp(v-v.max()); v/=v.sum(); j=int(v[:-1].argmax()); sal.append((ks[j],v[j]))
    return sal

def exportar(path,M,p,w):
    n,d=M['c'].shape
    with open(path,'wb') as f:
        f.write(struct.pack('>4i',2,n,d,D))
        for i in M['ids']: b=i.encode(); f.write(struct.pack('>H',len(b))+b)
        for a in(M['m'],M['p'],M['c']): f.write(np.ascontiguousarray(a).astype('>f4').tobytes())
        f.write(struct.pack('>3i',NP,72,len(p.pts[0]))); f.write(np.round(p.mu*32767).astype('>i2').tobytes())
        for k in range(n):
            t=p.C[k][p.pts[k]]; s=np.abs(t).max(1)
            f.write(p.pts[k].astype('>i2').tobytes()+p.tau[k].astype('>f4').tobytes()+s.astype('>f4').tobytes()+np.round(t/s[:,None]*127).astype(np.int8).tobytes())
        f.write(np.asarray(w).astype('>f4').tobytes())

def completar(M,path,n=400):
    ob=[k for k in o if k[:3] in('rop','con','rec','cer')]
    with Pool() as p: res=p.map(aprender,[(k,1000+i,n) for i,k in enumerate(ids)]+[('anv-'+k,5000+i,n//8+1) for i,k in enumerate(ob)],chunksize=2)
    m=len(ids); T=np.stack([a[1] for a in res[:m]]+[np.mean([a[1] for a in res[m:]],0)]).astype(np.float32); K=np.stack([a[2] for a in res[:m]]+[np.concatenate([a[2] for a in res[m:]])[:40]]).astype(np.float32)
    import tempfile; np.savez(tempfile.gettempdir()+'/monedas-puntos.npz',T=T.astype(np.float16),K=K.astype(np.float16))   # lo usa reales.py
    p_=Pts((T,K)); p_.Q=p_.resp=None; ms=sub(M)
    J=[('rough',k,10000+i*100+j) for i,k in enumerate(SOL) for j in range(12)]+[('sim',k,50000+i*100+j) for i,k in enumerate(SOL) for j in range(6)]+[('anv',None,90000+j) for j in range(100)]
    with Pool(None,init,(ms,p_)) as p: datos=p.map(feats,J,chunksize=20)
    A1,Y1=arr(datos); A2,Y2=arr(datos,True); A=np.concatenate([A1,A2]); Y=np.concatenate([Y1,Y2]); W=np.concatenate([np.ones(len(Y1)),np.full(len(Y2),.5)])
    w=minimize(lambda w:-(W*logp(w,A)[np.arange(len(Y)),Y]).mean()+1e-5*(w@w),[10,10,3,0,8],method='BFGS').x
    exportar(path,M,p_,w); print('pesos',w.round(2))
    # Comprobacion con semillas nuevas: seis tomas seguidas de cada moneda.
    J=[('rough',k,400000+i*10+j) for i,k in enumerate(SOL) for j in range(6)]+[('sim',k,500000+i*10+j) for i,k in enumerate(SOL) for j in range(3)]
    with Pool(None,init,(ms,p_)) as p: S=p.map(job,J,chunksize=8); SR=p.map(job,[('real',v,i) for i,v in enumerate(shots(40,seed=77))],chunksize=8)
    for nombre,X,ajena in(('simuladas',S,0),('ajenas al catalogo',S,1),('real con-07',[x for x in SR if x[0]=='con-07'],0),('real fau-07',[x for x in SR if x[0]=='fau-07'],0)):
        H=[(k,camara(w,R,k if ajena else None)) for k,R in X]; seg=lambda h,t:t>0 and h[t][1]>=.95
        print(nombre,' '.join('%d tomas: seguras %.3f, errores %.4f;'%(t+1,np.mean([seg(h,t) for _,h in H]),np.mean([any(seg(h,u) and (ajena or h[u][0]!=k) for u in range(t+1)) for k,h in H])) for t in(1,2,3,5)))
