/* Mismo calculo que CoinView en CoinVision.kt. Si cambias uno, cambia el otro y vuelve a entrenar. */
#include <math.h>
#include <string.h>
#define N 72
/* Moneda puesta derecha a 72x72 con contraste local igualado; lo que vio la red neuronal al entrenar. */
static void gauss(float*a,float s,float*t){int r=(int)ceilf(3*s);float k[64],z=0;for(int i=-r;i<=r;i++){k[i+r]=expf(-i*i/(2*s*s));z+=k[i+r];}for(int i=0;i<=2*r;i++)k[i]/=z;
 for(int y=0;y<N;y++)for(int x=0;x<N;x++){float v=0;for(int i=-r;i<=r;i++){int q=x+i;if(q>=0&&q<N)v+=k[i+r]*a[y*N+q];}t[y*N+x]=v;}
 for(int y=0;y<N;y++)for(int x=0;x<N;x++){float v=0;for(int i=-r;i<=r;i++){int q=y+i;if(q>=0&&q<N)v+=k[i+r]*t[q*N+x];}a[y*N+x]=v;}}
void ojo(const unsigned char*g,int w,int h,float cx,float cy,float r,float rot,float sc,float dx,float dy,float*out){
 static __thread float a[N*N],b[N*N],m[N*N],t[N*N];float c=cosf(rot),s=sinf(rot);int k=(int)ceilf(2*r/N/sc);k=k<1?1:k>5?5:k;double gs=0,gn=0;
 for(int y=0;y<N;y++)for(int x=0;x<N;x++){int i=y*N+x;float px=(x+.5f)/N*2-1,py=(y+.5f)/N*2-1;m[i]=px*px+py*py<.90f*.90f?1:0;a[i]=0;if(m[i]==0)continue;float v=0;
  for(int j=0;j<k;j++)for(int q=0;q<k;q++){float X=((x+(q+.5f)/k)/N*2-1-dx)/sc,Y=((y+(j+.5f)/k)/N*2-1-dy)/sc,fx=cx+r*(X*c+Y*s)-.5f,fy=cy+r*(-X*s+Y*c)-.5f;fx=fx<0?0:fx>w-1?w-1:fx;fy=fy<0?0:fy>h-1?h-1:fy;int x0=(int)fx,y0=(int)fy,x1=x0+1<w?x0+1:x0,y1=y0+1<h?y0+1:y0;float u=fx-x0,z=fy-y0;
   v+=(g[y0*w+x0]*(1-u)+g[y0*w+x1]*u)*(1-z)+(g[y1*w+x0]*(1-u)+g[y1*w+x1]*u)*z;}a[i]=v/(k*k);}
 memcpy(out,a,sizeof a);memcpy(b,m,sizeof m);gauss(a,6,t);gauss(b,6,t);
 for(int i=0;i<N*N;i++){if(m[i]==0){out[i]=0;a[i]=0;continue;}out[i]-=a[i]/b[i];a[i]=out[i]*out[i];gs+=a[i];gn++;}
 float gv=gs/gn;gauss(a,6,t);for(int i=0;i<N*N;i++){if(m[i]==0)continue;float v=out[i]/sqrtf(a[i]/b[i]+.15f*gv+1.0f);out[i]=v>3?3:v<-3?-3:v;}}
