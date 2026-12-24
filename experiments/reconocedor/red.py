"""Red convolucional pequena: 293 mil pesos. Entrada 72x72; salida: disenos + escudo + ninguna."""
import jax,jax.numpy as jnp,numpy as np,optax,pickle,time
# capas: (canales, nucleo, paso)
ARQ=[(12,5,2),(24,3,2),(48,3,2),(64,3,1),(64,3,2)]; DEN=128
def init_red(key,nc):
    P=[];S=[];c=1
    for (n,k,s) in ARQ:
        key,a=jax.random.split(key); P.append(dict(w=jax.random.normal(a,(k,k,c,n))*np.sqrt(2/(k*k*c)),g=jnp.ones(n),b=jnp.zeros(n))); S.append((jnp.zeros(n),jnp.ones(n))); c=n
    key,a,b=jax.random.split(key,3); P.append(dict(w=jax.random.normal(a,(5*5*c,DEN))*np.sqrt(2/(25*c)),b=jnp.zeros(DEN))); P.append(dict(w=jax.random.normal(b,(DEN,nc))*.05,b=jnp.zeros(nc))); return P,S
def red(P,S,x,train,key=None,emb=False):
    N=[]
    for p,(m,v),(n,k,s) in zip(P,S,ARQ):
        q=k//2; x=jax.lax.conv_general_dilated(x,p['w'],(s,s),[(q,q),(q,q)],dimension_numbers=('NHWC','HWIO','NHWC'))
        if train: mu=x.mean((0,1,2)); va=x.var((0,1,2)); N.append((.97*m+.03*mu,.97*v+.03*va))
        else: mu,va=m,v
        x=jax.nn.relu((x-mu)/jnp.sqrt(va+1e-4)*p['g']+p['b'])
    x=x.reshape(len(x),-1)
    if train: key,a,b=jax.random.split(key,3); x=x*jax.random.bernoulli(a,.8,x.shape)/.8
    x=jax.nn.relu(x@P[-2]['w']+P[-2]['b'])
    if train: x=x*jax.random.bernoulli(b,.7,x.shape)/.7
    z=x@P[-1]['w']+P[-1]['b']; return (z,N) if train else z
def aug(x,k):
    a,b,c,d,e=jax.random.split(k,5); n=len(x); x=x.astype(jnp.float32)/42
    x=x*jnp.where(jax.random.bernoulli(a,.5,(n,1,1,1)),1.,-1.)          # la luz puede invertir claros y oscuros
    u=jax.image.resize(jax.random.uniform(b,(n,4,4,1),minval=.35,maxval=1.45),(n,72,72,1),'linear'); x=x*u+jax.random.normal(c,x.shape)*jax.random.uniform(d,(n,1,1,1),maxval=.35)
    ij=jax.random.randint(e,(n,2),0,60); yy,xx=jnp.arange(72)[None,:,None],jnp.arange(72)[None,None,:]; h=((yy>=ij[:,0,None,None])&(yy<ij[:,0,None,None]+16)&(xx>=ij[:,1,None,None])&(xx<ij[:,1,None,None]+16))[...,None]
    return jnp.where(h,0.,x)
def entrenar(X,y,Xv,yv,nc,ep,seed=0,fuera=(),lr=2e-3,bs=128,out=None,ini=None):
    s=~np.isin(y,list(fuera)); X=X[s];y=y[s]; P,S=ini if ini is not None else init_red(jax.random.PRNGKey(seed),nc); st=len(y)//bs; op=optax.adamw(optax.warmup_cosine_decay_schedule(1e-4,lr,st,st*ep,1e-5),weight_decay=2e-3); O=op.init(P); key=jax.random.PRNGKey(seed+9); g=np.random.default_rng(seed)
    def loss(P,S,x,t,k):
        a,b=jax.random.split(k); z,N=red(P,S,aug(x,a),True,b); q=jax.nn.one_hot(t,nc)*.97+.03/nc; return -(q*jax.nn.log_softmax(z)).sum(1).mean(),N
    @jax.jit
    def paso(P,S,O,x,t,k): (l,N),d=jax.value_and_grad(loss,has_aux=True)(P,S,x,t,k); u,O=op.update(d,O,P); return optax.apply_updates(P,u),N,O,l
    ev=jax.jit(lambda P,S,x:red(P,S,x.astype(jnp.float32)/42,False))
    for e in range(ep):
        t0=time.time(); o=g.permutation(len(y)); L=0
        for i in range(st):
            j=np.sort(o[i*bs:i*bs+bs]); key,k=jax.random.split(key); P,S,O,l=paso(P,S,O,X[j][...,None],y[j].astype(np.int32),k); L+=float(l) if i%20==0 else 0
        z=np.concatenate([np.asarray(ev(P,S,Xv[i:i+500][...,None])) for i in range(0,len(Xv),500)]); m=yv<nc-2; print(e,'perdida %.3f'%(L/(st/20)),'monedas %.3f escudo %.3f nada %.3f'%((z.argmax(1)==yv)[m].mean(),(z.argmax(1)==yv)[yv==nc-2].mean(),(z.argmax(1)==yv)[yv==nc-1].mean()),'%.0fs'%(time.time()-t0),flush=True)
        if out: pickle.dump(jax.tree.map(np.asarray,(P,S)),open(out,'wb'))
    return P,S
