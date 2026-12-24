#!/usr/bin/env python3
"""Ultimo paso: ensena al reconocedor con fotos reales y genera coin_model.bin.

Uso:  python entrenar.py                       # deja los datos base en la carpeta temporal
      python reales.py copia1.zip [copia2.zip ...] [nombres.json]

Los ZIP son los de "Guardar" en Ajustes; conviene pasar todos los que se tengan, porque cada entrenamiento
empieza desde la red base. Las fotos son de su dueno y no se guardan en el repositorio.
nombres.json corrige etiquetas: {"con-09_xxxx.png": "con-07"}; con null la foto no se usa. Las muy sospechosas se listan y no se usan, pero
no detecta todas: revisa siempre la hoja de monedas que deja en la carpeta temporal.
La unica imagen incluida es la de esp-01, que no tiene lamina de catalogo.
"""
import hashlib, json, sys, zipfile
import cerebro as CE
from cerebro import *
from puntos import OFF
from entrenar import descs, fields, scores, R as LAMINAS

TMP=Path(tempfile.gettempdir()); NUEVAS=['esp-01']; IDS2=ids+NUEVAS+['anverso','nada']; N=len(IDS2)-1; NADA=N
DES=len(NUEVAS); ACT2=np.array([i for i,k in enumerate(IDS2) if k[:3] not in('bic','pla')])
gris=lambda b:cv2.cvtColor(b[...,:3],cv2.COLOR_BGR2GRAY)

# --- Lectura y enderezado ----------------------------------------------------------------------------
def leer(zips,nombres):
    vistos=set(); L=[]
    for zip_ in zips:
      with zipfile.ZipFile(zip_) as z:
        for n in sorted(z.namelist()):
            if not n.startswith('photos/'): continue
            b=z.read(n); h=hashlib.sha256(b).hexdigest(); n=n[7:]
            if h in vistos or nombres.get(n,'')is None: continue
            vistos.add(h); L.append((n,nombres.get(n,n.split('_')[0]),gris(cv2.imdecode(np.frombuffer(b,np.uint8),cv2.IMREAD_UNCHANGED))))
    return L
def red_actual(ruta):
    """la red del modelo que ya usa la app: conoce todos los disenos y sirve para enderezar las fotos nuevas"""
    with open(ruta,'rb') as f:
        ent=lambda n=1:struct.unpack('>%di'%n,f.read(4*n)); dec=lambda n:np.frombuffer(f.read(4*n),'>f4').astype(np.float32)
        _,n,d,t=ent(4); I=[f.read(struct.unpack('>H',f.read(2))[0]).decode() for _ in range(n)]; f.seek(4*(t+t*d+n*d),1)
        a,b,q=ent(3); f.seek(2*a*b+n*(q*2+q*4+q*4+q*b)+24,1); assert I==IDS2[:-1],'el modelo tiene otro catalogo'
        def pesos(o,m): e=dec(o); w=np.frombuffer(f.read(o*m),np.int8).reshape(o,m)*(e[:,None]/127); return w.astype(np.float32).T,dec(o)
        C=[]
        for _ in range(ent()[0]): k,_s,i,o=ent(4); w,c=pesos(o,k*k*i); C.append((w.reshape(k,k,i,o),c))
        D_=[]
        for _ in range(2): i,o=ent(2); D_.append(pesos(o,i))
        return C,D_
def init_red(red): CE.RED=red
def probs(g,c,P,act=None):
    z=nn(CE.RED,np.stack([ojo(g,c,p) for p in P])).astype(np.float64); z=z if act is None else z[:,act]; e=np.exp(z-z.max(1,keepdims=True)); return e/e.sum(1,keepdims=True)
def enderezar(a):
    """busca el giro en que la red base mejor ve el diseno indicado; avisa si ve otro con claridad"""
    n,k,g=a; h=g.shape[0]; c=(h/2,h/2,h/2*.995); j=IDS2.index(k); P=np.array([[np.deg2rad(t),1,0,0] for t in range(0,360,5)],np.float32); v=probs(g,c,P); m=v[:,:N-1].max(0); best=(-1,None)
    for p in P[np.argsort(-v[:,j])[:3]]:
        for _ in range(4):
            Q=np.array([p+np.array(d,np.float32) for d in [(0,0,0,0)]+[(s*np.deg2rad(t),0,0,0) for s in(-1,1) for t in(1.5,4)]+[(0,s*.025,0,0) for s in(-1,1)]+[(0,0,s*.02,0) for s in(-1,1)]+[(0,0,0,s*.02) for s in(-1,1)]],np.float32); e=probs(g,c,Q)[:,j]; p=Q[e.argmax()]
            if e.argmax()==0: break
        if e.max()>best[0]: best=(e.max(),p)
    p=best[1]; yy,xx=np.mgrid[0:h,0:h]; d=np.hypot(xx-h/2+.5,yy-h/2+.5)<h/2*.985; g=np.where(d,g,int(g[d].mean())).astype(np.uint8)
    M=cv2.getRotationMatrix2D((h/2,h/2),-np.degrees(p[0]),p[1]); M[:,2]+=p[2:]*h/2; u=cv2.resize(cv2.warpAffine(g,M,(h,h),borderMode=cv2.BORDER_REPLICATE),(260,260),interpolation=cv2.INTER_AREA)
    otra=int(m.argmax()); return n,k,u,(IDS2[otra] if otra!=j and m[otra]>.8 and m[j]<.1 else None)
def propias():
    L=[]
    for k in NUEVAS: g=gris(cv2.imread(LAMINAS+'pair_'+k.replace('-','_')+'.webp')); L.append((k,k,cv2.resize(g[:,:g.shape[0]],(260,260),interpolation=cv2.INTER_AREA)))
    return L

# --- Variantes de una foto real: otra luz, foco, contraste y ruido ------------------------------------
def variante(u,g):
    S=260; f=u.astype(np.float32)
    if g.random()<.6: f=f-cv2.GaussianBlur(f,(0,0),g.uniform(12,35))*g.uniform(.3,.95)
    f=(f-f.mean())*g.uniform(.45,1.5)+g.uniform(90,170); yy,xx=np.mgrid[0:S,0:S]/S-.5; b=g.uniform(0,2*np.pi); f+=g.uniform(0,90)*(xx*np.cos(b)+yy*np.sin(b))
    for _ in range(g.integers(0,3)):
        c=g.uniform(-.4,.4,2); f+=g.uniform(-40,90)*np.exp(-((xx-c[0])**2+(yy-c[1])**2)/g.uniform(.004,.05))
    if g.random()<.5: q=int(g.uniform(80,200)); f=cv2.resize(cv2.resize(f.astype(np.float32),(q,q),interpolation=cv2.INTER_AREA),(S,S),interpolation=cv2.INTER_LINEAR)
    a=np.float32([[0,0],[S,0],[S,S],[0,S]]); f=cv2.warpPerspective(f.astype(np.float32),cv2.getPerspectiveTransform(a,np.float32(a+g.uniform(-.02,.02,(4,2))*S)),(S,S),borderMode=cv2.BORDER_REPLICATE)
    f=cv2.GaussianBlur(f,(0,0),g.uniform(.3,2.6)); f+=g.normal(0,g.uniform(.5,7),f.shape); return np.clip(f,0,255).astype(np.uint8)
def lote(a):
    u,seed,n,mal=a; g=np.random.default_rng(seed); X=np.empty((n,72,72),np.int8)
    for i in range(n): p=pj(g); p=((np.deg2rad(g.uniform(22,338)),)+p[1:]) if mal else p; X[i]=np.round(ojo(variante(u,g),None,p)*42).astype(np.int8)
    return X
def lote_hog(a):
    u,k,seed,n,m=a; g=np.random.default_rng(seed); X=[];Lc=[]
    for i in range(n):
        im=variante(u,g); X.append(descs(fields(im),[[np.deg2rad(g.uniform(-4,4)),g.uniform(.97,1.03),g.uniform(-.015,.015),g.uniform(-.015,.015)]])[0])
        if i<m: Lc.append(local(im,None,(np.deg2rad(g.uniform(-2.5,2.5)),g.uniform(.98,1.02),g.uniform(-.015,.015),g.uniform(-.015,.015)))[0].astype(np.float16))
    return k,np.array(X,np.float32),np.array(Lc)

# --- Etapas 1 y 2 con fotos reales --------------------------------------------------------------------
def ajuste(X,y,n,reg=4.):
    D_=X.shape[1]; mu=np.stack([X[y==i].mean(0) for i in range(n)]); W=X-mu[y]; Sw=W.T@W/len(X); m=mu.mean(0); A=Sw+np.eye(D_)*np.trace(Sw)/D_*reg; w,V=np.linalg.eigh(A); Wh=V@np.diag(w**-.5)@V.T
    vt=np.linalg.svd((mu-m)@Wh,full_matrices=False)[2]; p=(Wh@vt[:n-1].T).astype(np.float32); c=(mu-m)@p; c/=np.linalg.norm(c,axis=1,keepdims=True); return dict(m=m.astype(np.float32),p=p,c=c.astype(np.float32),ids=IDS2[:-1])
def etapas(R):
    with get_context('fork').Pool() as p: H=p.map(lote_hog,[(u,k,11*10**6+i,200 if k in NUEVAS else 60,40 if k in NUEVAS else 20) for i,(_,k,u) in enumerate(R)],chunksize=2)
    d=np.load(TMP/'monedas-parecido.npz'); y=d['y'].astype(int); y=np.where(y>=75,y+DES,y); X=np.concatenate([d['X'].astype(np.float32)]+[h[1] for h in H]); y=np.concatenate([y]+[[IDS2.index(h[0])]*len(h[1]) for h in H]); M=ajuste(X,y,N)
    z=np.load(TMP/'monedas-puntos.npz'); T,K=[np.insert(z[q],[75]*DES,0,axis=0).astype(np.float32) for q in('T','K')]
    for k in {h[0] for h in H}:
        i=IDS2.index(k); L=np.concatenate([h[2] for h in H if h[0]==k]).astype(np.float32); s=np.random.default_rng(1).permutation(len(L))
        if k in NUEVAS: T[i]=L.mean(0); K[i]=L[s[np.arange(40)%len(L)]]
        else: T[i]=.6*T[i]+.4*L.mean(0); K[i][20:]=L[s[:20]]
    P=Pts((T,K)); P.Q=P.resp=None; return M,P

# --- Etapa 3: la red base se afina con las fotos ------------------------------------------------------
def _afinar(ruta,ini,ep):
    import red
    d=np.load(ruta); P,S=pickle.load(open(ini,'rb')); P=list(P); w,b=np.array(P[-1]['w']),np.array(P[-1]['b'])
    for _ in NUEVAS: w=np.insert(w,75,w[:,:75].mean(1),axis=1); b=np.insert(b,75,b[:75].mean())
    P[-1]=dict(w=w,b=b); P,S=red.entrenar(d['X'],d['y'],d['Xv'],d['yv'],N+1,ep,seed=4,lr=7e-4,ini=tuple(red.jax.tree.map(red.jnp.asarray,(P,S)))); return red.jax.tree.map(np.asarray,(P,S))
def afinar(R,ep,total=520):
    """cada diseno pesa parecido aunque tenga muchas o pocas fotos; si no, la red se inclina por el mas fotografiado"""
    J=[];Y=[]; C={k:sum(x[1]==k for x in R) for _,k,_ in R}
    for i,(_,k,u) in enumerate(R):
        m=int(1400/C[k]) if k in NUEVAS else int(np.clip(total/C[k],45,208)); J+=[(u,4*10**6+i*10,m,False),(u,4*10**6+i*10+5,14,True)]; Y+=[IDS2.index(k)]*m+[NADA]*14
    with get_context('fork').Pool() as p: X=np.concatenate(p.map(lote,J,chunksize=4))
    d=np.load(TMP/'monedas-datos.npz'); s=lambda y:np.where(y>=75,y+DES,y).astype(np.int16); ruta=TMP/'monedas-datos-reales.npz'
    np.savez(ruta,X=np.concatenate([d['X'],X]),y=np.concatenate([s(d['y']),np.array(Y,np.int16)]),Xv=d['Xv'],yv=s(d['yv']))
    with get_context('spawn').Pool(1) as p: q=p.apply(_afinar,(ruta,TMP/'monedas-red.pkl',ep))
    ruta.unlink(); return q

def promediar(antes,ahora,t=.35):
    """mezcla los pesos de la red que ya usa la app con los de la recien afinada. En el examen reconocio casi lo mismo
    que la nueva sola y se equivoco menos con disenos que no conoce"""
    return tuple([(a*(1-t)+b*t,c*(1-t)+d*t) for (a,c),(b,d) in zip(x,y)] for x,y in zip(antes,ahora))
def escribir(dst,M,P,red,w):
    """formato 3 completo"""
    n,d=M['c'].shape
    with open(dst,'wb') as f:
        f.write(struct.pack('>4i',3,n,d,M['p'].shape[0]))
        for i in M['ids']: b=i.encode(); f.write(struct.pack('>H',len(b))+b)
        for a in(M['m'],M['p'],M['c']): f.write(np.ascontiguousarray(a).astype('>f4').tobytes())
        f.write(struct.pack('>3i',P.mu.shape[0],72,len(P.pts[0]))); f.write(np.round(P.mu*32767).astype('>i2').tobytes())
        for k in range(n):
            t=P.C[k][P.pts[k]]; s=np.abs(t).max(1)+1e-12; f.write(P.pts[k].astype('>i2').tobytes()+P.tau[k].astype('>f4').tobytes()+s.astype('>f4').tobytes()+np.round(t/s[:,None]*127).astype(np.int8).tobytes())
        f.write(np.asarray(w).astype('>f4').tobytes()); C,Dn=red; f.write(struct.pack('>i',len(C)))
        for (k,c),s in zip(C,(2,2,2,1,2)): z=k.shape; f.write(struct.pack('>4i',z[0],s,z[2],z[3])); q8(f,k.reshape(-1,z[3]).T,c)
        for k,c in Dn: f.write(struct.pack('>2i',*k.shape)); q8(f,k.T,c)

# Certeza calibrada en cerebro.py. Recalibrarla con fotos reales no mejoro el examen, asi que se conserva.
PESOS=[0.65,8.82,-3.54,5.77,2.69,-1.36]

def main():
    zips=[a for a in sys.argv[1:] if not a.endswith('.json')]; extra=[a for a in sys.argv[1:] if a.endswith('.json')]; nombres=json.load(open(extra[0])) if extra else {}
    actual=str(Path(__file__).resolve().parents[2]/'app/src/main/assets/coin_model.bin'); ep=int(os.environ.get('VUELTAS','5')); salida=os.environ.get('SALIDA') or actual
    L=[x for x in leer(zips,nombres) if x[1] in IDS2]
    with get_context('fork').Pool(None,init_red,(red_actual(actual),)) as p: S=p.map(enderezar,L)
    for n,k,_,otra in S:
        if otra and n not in nombres: print('REVISAR',n,'dice',k,'pero parece',otra,'(no se usa)')
    T=[cv2.putText(cv2.createCLAHE(3,(4,4)).apply(cv2.resize(u,(200,200))),k+' '+n.split('_')[-1][:8],(3,12),0,.42,255,1) for n,k,u,_ in S]; T+=[np.zeros((200,200),np.uint8)]*((-len(T))%10)
    cv2.imwrite(str(TMP/'monedas-hoja.jpg'),np.vstack([np.hstack(T[i:i+10]) for i in range(0,len(T),10)])); print('Revisa los nombres a ojo en',TMP/'monedas-hoja.jpg')
    R=[(n,k,u) for n,k,u,otra in S if not otra or n in nombres]+propias(); print(len(R),'fotos de',len({x[1] for x in R}),'disenos')
    M,P=etapas(R); red=promediar(red_actual(actual),plegar(*afinar(R,ep))); escribir(salida,M,P,red,PESOS); print('listo',salida)
if __name__=='__main__': main()
