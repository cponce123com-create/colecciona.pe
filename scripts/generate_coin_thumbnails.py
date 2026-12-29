"""Prepara las imágenes de referencia que usa la app: recorta la moneda, empareja luz y tono y quita el fondo.
Uso: python3 scripts/generate_coin_thumbnails.py   (necesita opencv-python-headless y numpy)
Escribe app/src/main/assets/coin_thumbnails.zip (dibujo) y coin_obverses.zip (escudo). Deja hojas de revisión en /tmp."""
import cv2,numpy as np,re,zipfile,io,pathlib
R=str(pathlib.Path(__file__).resolve().parents[1]/'app/src/main')+'/'; D=str(pathlib.Path(__file__).resolve().parents[1]/'experiments/reconocedor/laminas')+'/'
N=480; yy,xx=np.mgrid[0:N,0:N]; d=np.hypot(xx-N/2+.5,yy-N/2+.5)/(N/2); m=d<.955
def armoniza(u,plata):
    L=cv2.cvtColor(u,cv2.COLOR_BGR2GRAY).astype(np.float32); w=m.astype(np.float32)
    bl=cv2.GaussianBlur(L*w,(0,0),N*.16)/np.maximum(cv2.GaussianBlur(w,(0,0),N*.16),1e-3)
    D_=L-bl; D_*=min(3.4,33/max(D_[m].std(),1)); L=np.clip(168+D_+(bl-bl[m].mean())*.3+(yy+xx-N)*-.033,8,253)
    t=(.985,.99,1) if plata else (.86,.955,1)
    a=np.clip((.972-d)*N/2+.5,0,1)*255
    return np.dstack([L*t[0],L*t[1],L*t[2],a]).astype(np.uint8)
def centra(q):
    h=min(q.shape[:2]); q=cv2.resize(q[:h,:h] ,(N,N),interpolation=cv2.INTER_CUBIC if h<N else cv2.INTER_AREA)
    s=q.astype(int); c0=np.median(np.concatenate([s[:6].reshape(-1,3),s[-6:].reshape(-1,3)]),0)
    mk=(np.abs(s-c0).sum(2)>26).astype(np.uint8); mk=cv2.morphologyEx(mk,cv2.MORPH_OPEN,np.ones((7,7),np.uint8))
    n,lab,st,_=cv2.connectedComponentsWithStats(mk); 
    if n<2: return q,(N/2,N/2,N/2)
    k=1+st[1:,4].argmax(); x,y,wd,hh=st[k][:4]; cx,cy,r=x+wd/2,y+hh/2,max(wd,hh)/2
    if r<N*.36 or abs(wd-hh)>N*.06: cx=cy=r=N/2
    f=N/2/r*1.01; return cv2.warpAffine(q,np.float32([[f,0,N/2-f*cx],[0,f,N/2-f*cy]]),(N,N),flags=cv2.INTER_CUBIC,borderMode=cv2.BORDER_REPLICATE),(cx,cy,r)
pares={p.stem[5:].replace('_','-') for p in pathlib.Path(D).glob('pair_*.webp')}; sin={'esp-01'}   # de esta solo hay foto de una cara
ids=sorted(pares|{f'fau-{i:02d}' for i in range(1,11)}|{f'muj-{i:02d}' for i in range(1,4)})
fau=[(54,124),(337,126),(615,126),(890,126),(68,449),(350,449),(622,449),(894,449),(336,758),(622,758)]
ar,ao={}, {}
for k in ids:
    pl=k[:3] in('bic','pla')
    if k in pares:
        a=cv2.imread(D+f'pair_{k.replace("-","_")}.webp'); s=min(a.shape[1]//2,a.shape[0]); rv=a[:s,:s]
        if k not in sin: o,_=centra(a[:s,s:2*s]); ao[k]=armoniza(o,pl)
    elif k[:3]=='fau': x,y=fau[int(k[-2:])-1]; rv=cv2.imread(D+'fauna_referencias.webp')[y:y+252,x:x+252]
    else: x=(int(k[-2:])-1)*220; rv=cv2.imread(D+'bcrp_mujeres.jpg')[:220,x:x+220]
    ar[k]=armoniza(centra(rv)[0],pl)
def hoja(A,f):
    F=np.array([34,15,90]); T=[]
    for k in ids:
        if k in A: u=cv2.resize(A[k],(160,160),interpolation=cv2.INTER_AREA).astype(float); al=u[...,3:]/255; T.append((u[...,:3]*al+F*(1-al)).astype(np.uint8))
    T+=[np.zeros((160,160,3),np.uint8)]*((-len(T))%12); cv2.imwrite(f,np.vstack([np.hstack(T[i:i+12]) for i in range(0,len(T),12)]))
# Escudo sin año para los diseños cuya otra cara no tenemos.
g=ao['cer-01'].copy(); q=np.zeros((N,N),np.uint8); cv2.rectangle(q,(int(N*.37),int(N*.80)),(int(N*.63),int(N*.92)),255,-1)
g[...,:3]=cv2.inpaint(g[...,:3],q,9,cv2.INPAINT_TELEA); ao['escudo']=g; ids.append('escudo')
hoja(ar,'/tmp/monedas-dibujo.jpg'); hoja(ao,'/tmp/monedas-escudo.jpg')
for A,f,t,q in((ar,'coin_thumbnails.zip',480,78),(ao,'coin_obverses.zip',360,72)):
    b=io.BytesIO()
    with zipfile.ZipFile(b,'w',zipfile.ZIP_STORED) as o:
        for k in ids:
            if k in A: i=zipfile.ZipInfo(k+'.webp',(2026,1,1,0,0,0)); o.writestr(i,cv2.imencode('.webp',cv2.resize(A[k],(t,t),interpolation=cv2.INTER_AREA),[cv2.IMWRITE_WEBP_QUALITY,q])[1].tobytes())
    open(R+'assets/'+f,'wb').write(b.getvalue()); print(f,len(b.getvalue()))
