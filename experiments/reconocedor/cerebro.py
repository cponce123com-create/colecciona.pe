"""Tercera etapa: la red neuronal ("el cerebro"), entrenada con miles de versiones gastadas. La llama entrenar.py.

Tarda cerca de hora y media en dos nucleos. Las redes quedan tambien en la carpeta temporal del sistema.
"""
import ctypes, os, pickle, struct, tempfile
from multiprocessing import get_context
from pathlib import Path
import cv2
import numpy as np
from numpy.lib.stride_tricks import sliding_window_view as SW
from scipy.optimize import minimize
import puntos as PU
from puntos import F, IDS, Pts, SOL, compilar, fp, frames, ids, init, local, o, r, rankp, real, rough, sim, sub, up

# --- Simulador de desgaste ---------------------------------------------------------------------------
def heights(ref,S=260):
    g=cv2.resize(ref,(S,S),interpolation=cv2.INTER_AREA).astype(np.float32); lo,hi=np.percentile(g,[5,97]); return np.clip((g-lo)/(hi-lo+1e-3),0,1)
def worn(ref,g,wear=None,rot=None,geo=True):
    """moneda gastada: se aplana lo alto, se pierde el detalle, queda la silueta; mugre en los bordes y brillo en lo alto"""
    S=260; w=g.uniform(0,1) if wear is None else wear; h=heights(ref)
    body=cv2.GaussianBlur(h,(0,0),g.uniform(1.5,3)+3*w); body=1/(1+np.exp(-(body-g.uniform(.25,.45))*g.uniform(8,16)))   # silueta sin detalle
    fine=cv2.GaussianBlur(h,(0,0),g.uniform(.7,1.2)+1.3*w); keep=np.clip(1-w*g.uniform(.8,1.15),0.05,1)
    patch=cv2.GaussianBlur(g.normal(0,1,(S,S)).astype(np.float32),(0,0),22); patch=np.clip(1+patch*22*(.25+.6*w),.1,1.5)      # desgaste desparejo
    H=body*g.uniform(.4,1)+fine*keep*patch*g.uniform(.5,1.2); H=cv2.GaussianBlur(H.astype(np.float32),(0,0),.6+1.2*w)
    gx=cv2.Sobel(H,5,1,0)/8; gy=cv2.Sobel(H,5,0,1)/8; a=g.uniform(0,2*np.pi); a2=g.uniform(0,2*np.pi); m=np.hypot(gx,gy)
    light=(gx*np.cos(a)+gy*np.sin(a))+g.uniform(0,.6)*(gx*np.cos(a2)+gy*np.sin(a2))
    dirt=np.clip(cv2.GaussianBlur(H,(0,0),3.5)-H,0,None)
    out=g.uniform(80,180)+light*g.uniform(150,650)*(1-.35*w)-m*g.uniform(-100,300)-dirt*g.uniform(0,220)+(H-H.mean())*g.uniform(-18,40)
    yy,xx=np.mgrid[0:S,0:S]/S-.5; b=g.uniform(0,2*np.pi); out+=g.uniform(0,100)*(xx*np.cos(b)+yy*np.sin(b))
    out+=cv2.GaussianBlur(g.normal(0,1,(S,S)).astype(np.float32),(0,0),6)*6*g.uniform(0,10+10*w)+cv2.GaussianBlur(g.normal(0,1,(S,S)).astype(np.float32),(0,0),1.5)*2*g.uniform(0,6+6*w)
    for _ in range(g.integers(0,int(20+40*w))):
        p=g.integers(0,S,2); q=p+g.integers(-45,45,2); l=np.zeros((S,S),np.float32); cv2.line(l,tuple(map(int,p)),tuple(map(int,q)),1,1,cv2.LINE_AA); out+=l*g.uniform(-25,25)
    for _ in range(g.integers(0,3)):
        c=g.uniform(-.35,.35,2); out+=g.uniform(20,90)*np.exp(-((xx-c[0])**2+(yy-c[1])**2)/g.uniform(.004,.03))
    bg=g.uniform(10,230); R_=np.hypot(xx,yy); out=np.where(R_<.497,out,bg)
    ang=g.uniform(0,360) if rot is None else rot
    M=cv2.getRotationMatrix2D((S/2,S/2),ang,g.uniform(.95,1.04)); M[:,2]+=g.uniform(-.02,.02,2)*S; t=np.eye(3); t[2,:2]=g.uniform(-.0004,.0004,2)
    out=cv2.warpPerspective(np.clip(out,0,255).astype(np.float32),t@np.vstack([M,[0,0,1]]),(S,S),borderValue=bg)
    out=cv2.GaussianBlur(out,(0,0),g.uniform(.5,2.)); out+=g.normal(0,g.uniform(1,7),out.shape); return np.clip(out,0,255).astype(np.uint8)
def realworn(im,g,k):
    """gasta las fotos reales: filtro que borra detalle y conserva contornos fuertes"""
    t=cv2.resize(im,(300,300),interpolation=cv2.INTER_AREA)
    if k: 
        t=cv2.medianBlur(t,2*k+1); t=cv2.addWeighted(t,.8,cv2.GaussianBlur(t,(0,0),5),.2,0)
    M=cv2.getRotationMatrix2D((150,150),g.uniform(0,360),g.uniform(.97,1.02)); t=cv2.warpAffine(t,M,(300,300),borderMode=1).astype(np.float32); t=cv2.GaussianBlur(t,(0,0),g.uniform(.3,1.5)); t=(t-128)*g.uniform(.5,1.1)+g.uniform(90,160)+np.linspace(-1,1,300)[None]*g.uniform(-30,30)+g.normal(0,g.uniform(1,5),t.shape); return np.clip(t,0,255).astype(np.uint8)

# --- Lo que ve la red: 72x72 con contraste igualado (en C) --------------------------------------------
OL=ctypes.CDLL(str(compilar('ojo'))); OL.ojo.argtypes=[up,ctypes.c_int,ctypes.c_int]+[F]*7+[fp]
def ojo(g,c,p):
    g=np.ascontiguousarray(g); h,w=g.shape; o_=np.empty((72,72),np.float32)
    if c is None: c=(w/2,h/2,(w+h)/4)
    OL.ojo(g,w,h,*map(float,c),*map(float,p),o_); return o_
def zero(f):
    def h(src,g):
        class W:
            def __getattr__(s,n): return getattr(g,n)
            def uniform(s,a=0,b=1,size=None): return 0. if a==0 and b==360 else g.uniform(a,b,size)
        return f(src,W())
    return h
rough_=zero(rough)
def photo(src,g):
    u=g.random()
    if u<.5: return worn(src,g,g.uniform(0,.85),rot=0)
    if u<.8: return rough_(src,g)
    if u<.93: return sim(src,g,g.uniform(.4,1.2),rot=0)
    return cv2.GaussianBlur(cv2.resize(src,(240,240)),(0,0),g.uniform(.5,3))
def falsa(g):
    """diseno inventado: mezcla de dos monedas, para que la red aprenda a decir 'ninguna'"""
    a,b=[cv2.resize(r[ids[i]],(260,260)) for i in g.choice(len(ids),2,replace=False)]; u=g.random()
    if u<.4: # corte recto
        an=g.uniform(0,2*np.pi); yy,xx=np.mgrid[0:260,0:260]/260-.5; m=1/(1+np.exp(-(xx*np.cos(an)+yy*np.sin(an)-g.uniform(-.08,.08))*80))
    elif u<.7: # centro cambiado
        yy,xx=np.mgrid[0:260,0:260]/260-.5; m=1/(1+np.exp((np.hypot(xx,yy)-g.uniform(.22,.33))*80))
    else: # centro volteado o girado de la misma moneda
        b=cv2.warpAffine(a,cv2.getRotationMatrix2D((130,130),g.uniform(60,300),1),(260,260)) if g.random()<.5 else a[:,::-1].copy(); yy,xx=np.mgrid[0:260,0:260]/260-.5; m=1/(1+np.exp((np.hypot(xx,yy)-g.uniform(.25,.36))*80))
    return (a*(1-m)+b*m).astype(np.uint8)
pj=lambda g:(np.deg2rad(g.normal(0,3)),g.uniform(.95,1.05),g.normal(0,.02),g.normal(0,.02))
ob=[k for k in o if k[:3] in('rop','con','rec','cer')]
def gen(a):
    k,seed,n=a; g=np.random.default_rng(seed); X=np.empty((n,72,72),np.int8)
    for i in range(n):
        if k=='anv': im=photo(o[ob[g.integers(len(ob))]],g); p=pj(g)
        elif k=='nada':
            u=g.random()
            if u<.55: im=photo(falsa(g),g); p=pj(g)
            elif u<.9: s=r[ids[g.integers(75)]] if g.random()<.8 else o[ob[g.integers(len(ob))]]; im=photo(s,g); p=pj(g); p=(np.deg2rad(g.uniform(25,335)),)+p[1:]
            else:
                im=np.full((260,260),128.,np.float32)
                for s in(2,5,12): im+=cv2.GaussianBlur(g.normal(0,1,(260,260)).astype(np.float32),(0,0),s)*s*g.uniform(5,40)
                im=np.clip(im,0,255).astype(np.uint8); p=pj(g)
        else: im=photo(r[k],g); p=pj(g)
        X[i]=np.round(ojo(im,None,p)*42).astype(np.int8)
    return X

def datos(n,s0):
    L=ids+['anv','nada']; mult={'anv':2,'nada':14}; J=[];Y=[]
    for i,k in enumerate(L):
        for c in range(mult.get(k,1)*n//50): J.append((k,s0+i*1000+c,50)); Y+=[i]*50
    with get_context('fork').Pool() as p: return np.concatenate(p.map(gen,J,chunksize=4)),np.array(Y,np.int16)

# --- Red y entrenamiento (JAX, ver red.py) -----------------------------------------------------------
def _entrenar(ruta,ep,fuera):
    import red
    d=np.load(ruta); P,S=red.entrenar(d['X'],d['y'],d['Xv'],d['yv'],len(IDS)+1,ep,fuera=fuera); return red.jax.tree.map(np.asarray,(P,S))
def entrenar_red(ruta,ep,fuera=()):
    """en un proceso aparte: JAX no convive bien con los procesos del simulador"""
    with get_context('spawn').Pool(1) as p: return p.apply(_entrenar,(ruta,ep,fuera))

# --- Reconocimiento completo, igual que CoinClassifier.rank ------------------------------------------
def load(path):
    b=open(path,'rb').read(); _,n,d,D_=struct.unpack('>4i',b[:16]); p=16; I=[]
    for _ in range(n): l=struct.unpack('>H',b[p:p+2])[0]; I.append(b[p+2:p+2+l].decode()); p+=2+l
    def fl(c): 
        nonlocal p; a=np.frombuffer(b,'>f4',c,p).astype(np.float32); p+=4*c; return a
    M=dict(ids=I,m=fl(D_),p=fl(D_*d).reshape(D_,d),c=fl(n*d).reshape(n,d)); N_,z,K=struct.unpack('>3i',b[p:p+12]); p+=12
    P_=Pts.__new__(Pts); P_.mu=np.frombuffer(b,'>i2',N_*z,p).astype(np.float32).reshape(N_,z)/32767; p+=2*N_*z; P_.pts=[];P_.tau=[]; P_.C=np.zeros((n,N_,z),np.float32)
    for k in range(n):
        q=np.frombuffer(b,'>i2',K,p).astype(int); p+=2*K; t=fl(K); s=fl(K); x=np.frombuffer(b,np.int8,K*z,p).reshape(K,z)*s[:,None]/127; p+=K*z; P_.pts.append(q); P_.tau.append(t); P_.C[k][q]=x
    return M,P_,fl(5)
LV=[(0,.2),(.2,.4),(.4,.6),(.6,.75)]
def cases(per=3,seed=0):
    J=[('w%d'%l,k,900000+seed+l*100000+i*10+j) for l in range(4) for i,k in enumerate(SOL) for j in range(per)]
    J+=[('t%d'%l,'rop-01',2000000+seed+l*1000+j) for l in range(4) for j in range(30)]
    J+=[('r%d'%q,k,3000000+seed+q*100+j) for q in(0,1,2,3,4) for k in('con-07','fau-07') for j in range(25)]; return J
def image(a):
    kind,k,seed=a; g=np.random.default_rng(seed)
    if kind[0] in 'wt': l=LV[int(kind[1])]; return worn(r[k],g,g.uniform(*l)),g
    return realworn(real()[k],g,int(kind[1])),g
def plegar(P,S):
    """funde la normalizacion en los filtros: queda una red simple de convoluciones"""
    C=[]
    for p,(m,v) in zip(P,S): a=p['g']/np.sqrt(v+1e-4); C.append(((p['w']*a).astype(np.float32),(p['b']-m*a).astype(np.float32)))
    return C,[(q['w'].astype(np.float32),q['b'].astype(np.float32)) for q in P[-2:]]
def nn(R_,x):
    C,Dn=R_; x=x[...,None]
    for (w,b),s in zip(C,(2,2,2,1,2)):
        q=w.shape[0]//2; y=np.pad(x,((0,0),(q,q),(q,q),(0,0))); v=SW(y,(w.shape[0],)*2,axis=(1,2))[:,::s,::s]; n,h,l=v.shape[:3]; x=np.maximum(v.transpose(0,1,2,4,5,3).reshape(n*h*l,-1)@w.reshape(-1,w.shape[3])+b,0).reshape(n,h,l,-1)
    x=np.maximum(x.reshape(len(x),-1)@Dn[0][0]+Dn[0][1],0); return x@Dn[1][0]+Dn[1][1]
RED=None; ACT=np.array([i for i,k in enumerate(IDS) if k[:3] not in('bic','pla')]+[76]); POS={i:j for j,i in enumerate(ACT)}
def init3(m,p,red):
    global RED
    init(m,p); RED=red
def todo(im,c,fuera=None):
    """candidatas con (parecido, puntos, respuesta, log-prob de la red)"""
    q=rankp(PU.MS,im,c); poses=[]
    for a_,s,p in q[:8]:
        if all(abs(p-z).max()>1e-6 for z in poses): poses.append(p)
    poses=poses[:6]; z=nn(RED,np.stack([ojo(im,c,p) for p in poses])).astype(np.float64)[:,ACT]
    pr=np.exp(z-z.max(1,keepdims=True)); pr/=pr.sum(1,keepdims=True); bp=pr[:,:-1].argmax(0) if 0 else pr.argmax(0); mejor=pr.max(0)
    info={a_:(s,p) for a_,s,p in q}; cand=[a_ for a_,_,_ in q[:5]]
    for j in np.argsort(-mejor[:-1])[:3]:
        k=IDS[ACT[j]]
        if k not in cand: cand.append(k)
    loc={}; R=[]
    for a_ in cand:
        j=POS[IDS.index(a_)]; s,p=info[a_]; 
        if mejor[j]>.05: p=poses[bp[j]]
        t=tuple(np.round(p,5)); 
        if t not in loc: loc[t]=local(im,c,p)[0]
        f_,m,_h=PU.P.check(loc[t],IDS.index(a_)); R.append((a_,s,f_,m,np.log(max(mejor[j],1e-6))))
    return R
def job3(a):
    if a[0]=='falsa': g=np.random.default_rng(a[2]); im=worn(falsa(g),g,g.uniform(0,.5))
    elif a[0]=='anv': g=np.random.default_rng(a[2]); s=list(o); im=worn(o[s[g.integers(len(s))]],g,g.uniform(0,.6))
    elif a[0] in('rough','sim'): g=np.random.default_rng(a[2]); im=(rough if a[0]=='rough' else sim)(r[a[1]],g)
    else: im,g=image(a[:3])
    return a,[todo(t,None) for t in frames(im,g,a[3] if len(a)>3 else 4)]

# --- Certeza final -----------------------------------------------------------------------------------
def cam(w,R,sin=None):
    acc={}; piso=0.; sal=[]
    for f_ in R:
        L={x[0]:w[0]*x[1]+w[1]*x[2]+w[2]*x[3]+w[3]*x[2]**2+w[4]*x[4]-w[5] for x in f_ if x[0]!=sin}
        now=max(L.values()); 
        for k in set(acc)|set(L): acc[k]=.9*acc.get(k,piso)+.7*max(L.get(k,-6.),-6.)
        piso=.9*piso-4.2; ks=list(acc); v=np.array([acc[k] for k in ks]+[0.]); v=np.exp(v-v.max()); v/=v.sum(); j=int(v[:-1].argmax()); u=np.array(list(L.values())+[0.]); u=np.exp(u-u.max()); sal.append((ks[j],v[j],list(L)[int(np.argmax(u[:-1]))],u[:-1].max()/u.sum()))
    return sal
def con(red,J,M,P_):
    with get_context('fork').Pool(None,init3,(sub(M),P_,red)) as p: return p.map(job3,J,chunksize=8)
def informe(w,S,U):
    for t in sorted({a[0] for a,_ in S}):
        X=[(a[1] or ('anverso' if t=='anv' else '-'),cam(w,R)) for a,R in S if a[0]==t]
        f=lambda n,th:'%d tomas: ok %.2f segura %.3f mala %.3f'%(n+1,np.mean([h[n][0]==k for k,h in X]),np.mean([h[n][0]==k and h[n][1]>=th for k,h in X]),np.mean([any(h[u][0]!=k and h[u][0]!='anverso' and h[u][1]>=th for u in range(1,n+1)) for k,h in X]))
        print(t,'| 1 toma ok %.2f segura %.3f mala %.3f |'%(np.mean([h[0][2]==k for k,h in X]),np.mean([h[0][2]==k and h[0][3]>=.9 for k,h in X]),np.mean([h[0][2]!=k and h[0][2]!='anverso' and h[0][3]>=.9 for k,h in X])),f(2,.95),'|',f(3,.95))
    X=[cam(w,R,a[1]) for a,R in U]; print('disenos desconocidos aceptados: 1 toma %.3f, 3 tomas %.3f, 4 tomas %.3f'%(np.mean([h[0][3]>=.9 and h[0][2]!='anverso' for h in X]),np.mean([any(h[u][1]>=.95 and h[u][0]!='anverso' for u in(1,2)) for h in X]),np.mean([any(h[u][1]>=.95 and h[u][0]!='anverso' for u in(1,2,3)) for h in X])))
    for k in('con-07','fau-07'): print(k,'real segura 1 toma',np.mean([cam(w,R)[0][3]>=.9 for a,R in S if a[0][0]=='r' and a[0]!='rough' and a[1]==k]))
def fila(R,k,drop=None,n=8):
    R=[x for x in R if x[0]!=drop][:n]; X=np.array([[x[1],x[2],x[3],x[2]**2,x[4]] for x in R]+[[0,0,0,0,-14]]*(n-len(R))); I=[x[0] for x in R]; return X,(I.index(k) if k in I else n)
def calibrar(M,P_,rd,rl,FU):
    """las monedas "desconocidas" salen de una red que nunca vio esos disenos"""
    A=con(rd,[('w%d'%l,k,31000000+l*100000+i*20+j,1) for l in range(4) for i,k in enumerate(SOL) for j in range(4)]+[(q,k,(33 if q=='rough' else 34)*1000000+i*20+j,1) for q in('rough','sim') for i,k in enumerate(SOL) for j in range(4)]+[('anv',None,35000000+j,1) for j in range(150)]+[('falsa',None,36000000+j,1) for j in range(200)],M,P_)
    U=con(rl,[(q,k,37000000+n*100000+i*100+j,1) for n,q in enumerate(('w0','w1','w2','rough')) for i,k in enumerate(FU) for j in range(25)],M,P_)
    D_=[fila(R[0],'anverso' if a[0]=='anv' else a[1]) for a,R in A]+[fila(R[0],None,a[1]) for a,R in U]
    W=np.array([.08 if a[0]=='falsa' else 1. for a,R in A]+[2.]*len(U)); X=np.stack([d[0] for d in D_]);Y=np.array([d[1] for d in D_])
    def lp(w): L=X@w[:5]-w[5]; L=np.concatenate([L,np.zeros((len(X),1))],1); L-=L.max(1,keepdims=True); return L-np.log(np.exp(L).sum(1,keepdims=True))
    return minimize(lambda w:-(W*lp(w)[np.arange(len(Y)),Y]).mean()+3e-5*(w@w),[8,8,0,0,1,5],method='BFGS').x

# --- Formato 3 de coin_model.bin ---------------------------------------------------------------------
def q8(f,w,b):  # w: (salida, entrada)
    s=np.abs(w).max(1)+1e-12; f.write(s.astype('>f4').tobytes()); f.write(np.round(w/s[:,None]*127).astype(np.int8).tobytes()); f.write(b.astype('>f4').tobytes())
def exportar3(dst,v2,red,w):
    b=bytearray(open(v2,'rb').read()); b[:4]=struct.pack('>i',3); f=open(dst,'wb'); f.write(b[:-20]); f.write(np.asarray(w).astype('>f4').tobytes())
    C,Dn=red; f.write(struct.pack('>i',len(C)))
    for (k,c),s in zip(C,(2,2,2,1,2)): n=k.shape; f.write(struct.pack('>4i',n[0],s,n[2],n[3])); q8(f,k.reshape(-1,n[3]).T,c)
    for k,c in Dn: f.write(struct.pack('>2i',*k.shape)); q8(f,k.T,c)
    f.close()

def completar(v2,salida,n=1100,ep=14):
    M,P_,_=load(v2); tmp=Path(tempfile.gettempdir()); fuera=tuple(range(3,len(ids),8)); FU=[ids[i] for i in fuera if ids[i] in SOL]; ruta=tmp/'monedas-datos.npz'
    Xv,yv=datos(50,77000000); X,y=datos(n,21000000); np.savez(ruta,X=X,y=y,Xv=Xv,yv=yv); del X
    rd=entrenar_red(ruta,ep); pickle.dump(rd,open(tmp/'monedas-red.pkl','wb')); rl=entrenar_red(ruta,max(2,ep*4//7),fuera); pickle.dump(rl,open(tmp/'monedas-red-parcial.pkl','wb'))   # monedas-datos.npz queda para reales.py
    rd,rl=plegar(*rd),plegar(*rl); w=calibrar(M,P_,rd,rl,FU); print('pesos',w.round(2)); exportar3(salida,v2,rd,w)
    S=con(rd,cases()+[('anv',None,7100000+i) for i in range(80)]+[('rough',k,7200000+i*10+j) for i,k in enumerate(SOL) for j in range(3)],M,P_)
    U=con(rl,[(q,k,7300000+n_*10000+i*100+j) for n_,q in enumerate(('w0','w1','w2')) for i,k in enumerate(FU) for j in range(12)],M,P_); informe(w,S,U)
