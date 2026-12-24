/* Mismo calculo que LocalRelief en CoinVision.kt. Si cambias uno, cambia el otro y vuelve a entrenar. */
#include <math.h>
#include <string.h>
#define N 160
#define B 8
#define PI 3.14159265358979f
#define G0 16
#define GS 4
#define GN 33
#define CW 7
static void gauss(float*a,int n,float s,float*t){int r=(int)ceilf(3*s);float k[64],z=0;for(int i=-r;i<=r;i++){k[i+r]=expf(-i*i/(2*s*s));z+=k[i+r];}for(int i=0;i<=2*r;i++)k[i]/=z;
 for(int y=0;y<n;y++)for(int x=0;x<n;x++){float v=0;for(int i=-r;i<=r;i++){int q=x+i;q=q<0?0:q>=n?n-1:q;v+=k[i+r]*a[y*n+q];}t[y*n+x]=v;}
 for(int y=0;y<n;y++)for(int x=0;x<n;x++){float v=0;for(int i=-r;i<=r;i++){int q=y+i;q=q<0?0:q>=n?n-1:q;v+=k[i+r]*t[q*n+x];}a[y*n+x]=v;}}
/* out: GN*GN*72 descriptores locales de la moneda puesta derecha segun la pose; en: energia */
void local(const unsigned char*g,int w,int h,float cx,float cy,float r,float rot,float sc,float dx,float dy,float*out,float*en){
 static __thread float a[N*N],m[N*N],e[N*N],an[N*N],t[N*N],I[B][(N+1)*(N+1)];float c=cosf(rot),s=sinf(rot);float st=2*r/N/sc;int k=(int)ceilf(st);k=k<1?1:k>4?4:k;
 for(int y=0;y<N;y++)for(int x=0;x<N;x++){float v=0;for(int j=0;j<k;j++)for(int i=0;i<k;i++){float X=((x+(i+.5f)/k)/N*2-1-dx)/sc,Y=((y+(j+.5f)/k)/N*2-1-dy)/sc;
   float fx=cx+r*(X*c+Y*s)-.5f,fy=cy+r*(-X*s+Y*c)-.5f;fx=fx<0?0:fx>w-1?w-1:fx;fy=fy<0?0:fy>h-1?h-1:fy;int x0=(int)fx,y0=(int)fy,x1=x0+1<w?x0+1:x0,y1=y0+1<h?y0+1:y0;float u=fx-x0,q=fy-y0;
   v+=(g[y0*w+x0]*(1-u)+g[y0*w+x1]*u)*(1-q)+(g[y1*w+x0]*(1-u)+g[y1*w+x1]*u)*q;}a[y*N+x]=v/(k*k);}
 gauss(a,N,1.2f,t);memset(I,0,sizeof I);
 for(int y=0;y<N;y++)for(int x=0;x<N;x++){int l=x?x-1:0,R=x<N-1?x+1:x,u=y?y-1:0,d=y<N-1?y+1:y;float gx=a[y*N+R]-a[y*N+l],gy=a[d*N+x]-a[u*N+x];float px=(x+.5f)/N*2-1,py=(y+.5f)/N*2-1;
  m[y*N+x]=px*px+py*py<.92f*.92f?sqrtf(gx*gx+gy*gy):0;float f=atan2f(gy,gx)/PI;f-=floorf(f);an[y*N+x]=f>=1?0:f;e[y*N+x]=m[y*N+x]*m[y*N+x];}
 gauss(e,N,10.f,t);
 for(int y=0;y<N;y++){float row[B]={0};for(int x=0;x<N;x++){int i=y*N+x;float v=m[i]/(sqrtf(e[i])+.7f);if(v>2.5f)v=2.5f;float f=an[i]*B;int b=(int)f;float u=f-b;b%=B;row[b]+=v*(1-u);row[(b+1)%B]+=v*u;for(int q=0;q<B;q++)I[q][(y+1)*(N+1)+x+1]=I[q][y*(N+1)+x+1]+row[q];}}
 for(int j=0;j<GN;j++)for(int i=0;i<GN;i++){float*o=out+(j*GN+i)*72;int X=G0+i*GS,Y=G0+j*GS;float z=0;int n=0;
  for(int v=-1;v<=1;v++)for(int u=-1;u<=1;u++){int x0=X+u*CW-3,y0=Y+v*CW-3,x1=x0+CW,y1=y0+CW;x0=x0<0?0:x0;y0=y0<0?0:y0;x1=x1>N?N:x1;y1=y1>N?N:y1;for(int q=0;q<B;q++){float*S=I[q];float s=S[y1*(N+1)+x1]-S[y0*(N+1)+x1]-S[y1*(N+1)+x0]+S[y0*(N+1)+x0];s=s>0?s:0;z+=s;o[n++]=sqrtf(s);}}
  en[j*GN+i]=z;z=1/sqrtf(z+40.f);for(int q=0;q<72;q++)o[q]*=z;}}
