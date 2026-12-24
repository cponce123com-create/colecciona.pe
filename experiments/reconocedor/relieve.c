/* Mismo calculo que ReliefDescriptor en CoinVision.kt. Si cambias uno, cambia el otro y vuelve a entrenar. */
#include <math.h>
#include <stdlib.h>
#include <string.h>
#define S 96
#define C 12
#define B 8
#define D (C*C*B)
#define PI 3.14159265358979f
static void gauss(float*a,int n,float s,float*t){int r=(int)ceilf(3*s);float k[64],z=0;for(int i=-r;i<=r;i++){k[i+r]=expf(-i*i/(2*s*s));z+=k[i+r];}for(int i=0;i<=2*r;i++)k[i]/=z;
 for(int y=0;y<n;y++)for(int x=0;x<n;x++){float v=0;for(int i=-r;i<=r;i++){int q=x+i;q=q<0?0:q>=n?n-1:q;v+=k[i+r]*a[y*n+q];}t[y*n+x]=v;}
 for(int y=0;y<n;y++)for(int x=0;x<n;x++){float v=0;for(int i=-r;i<=r;i++){int q=y+i;q=q<0?0:q>=n?n-1:q;v+=k[i+r]*t[q*n+x];}a[y*n+x]=v;}}
/* campo de bordes: por pixel interior (x,y normalizados, magnitud, angulo en [0,1)) */
int fields(const unsigned char*g,int w,int h,float cx,float cy,float r,float*out){
 static __thread float a[S*S],m[S*S],e[S*S],an[S*S],t[S*S];float step=2*r/S;int k=(int)ceilf(step);k=k<1?1:k>5?5:k;
 for(int y=0;y<S;y++)for(int x=0;x<S;x++){float v=0;for(int j=0;j<k;j++)for(int i=0;i<k;i++){
   float fx=cx-r+(x+(i+.5f)/k)*step-.5f,fy=cy-r+(y+(j+.5f)/k)*step-.5f;fx=fx<0?0:fx>w-1?w-1:fx;fy=fy<0?0:fy>h-1?h-1:fy;int x0=(int)fx,y0=(int)fy,x1=x0+1<w?x0+1:x0,y1=y0+1<h?y0+1:y0;float u=fx-x0,q=fy-y0;
   v+=(g[y0*w+x0]*(1-u)+g[y0*w+x1]*u)*(1-q)+(g[y1*w+x0]*(1-u)+g[y1*w+x1]*u)*q;}a[y*S+x]=v/(k*k);}
 gauss(a,S,1.0f,t);
 for(int y=0;y<S;y++)for(int x=0;x<S;x++){int l=x?x-1:0,R=x<S-1?x+1:x,u=y?y-1:0,d=y<S-1?y+1:y;float gx=a[y*S+R]-a[y*S+l],gy=a[d*S+x]-a[u*S+x];float px=(x+.5f)/S*2-1,py=(y+.5f)/S*2-1;
   float q=px*px+py*py;m[y*S+x]=q<.92f*.92f?sqrtf(gx*gx+gy*gy):0;float f=atan2f(gy,gx)/PI;f-=floorf(f);an[y*S+x]=f>=1?0:f;e[y*S+x]=m[y*S+x]*m[y*S+x];}
 gauss(e,S,8.0f,t);int n=0;
 for(int y=0;y<S;y++)for(int x=0;x<S;x++){float px=(x+.5f)/S*2-1,py=(y+.5f)/S*2-1;if(px*px+py*py>=.88f*.88f)continue;float v=m[y*S+x]/(sqrtf(e[y*S+x])+1.0f);if(v>2.5f)v=2.5f;out[4*n]=px;out[4*n+1]=py;out[4*n+2]=v;out[4*n+3]=an[y*S+x];n++;}
 return n;}
void desc(const float*f,int n,float rot,float sc,float dx,float dy,float*o){memset(o,0,D*sizeof(float));float c=cosf(rot)*sc,s=sinf(rot)*sc,ra=rot/PI;
 for(int i=0;i<n;i++){float x=f[4*i],y=f[4*i+1],m=f[4*i+2];if(m<.15f)continue;float X=(x*c-y*s+dx+1)*.5f*C-.5f,Y=(x*s+y*c+dy+1)*.5f*C-.5f;float a=f[4*i+3]+ra;a-=floorf(a);a*=B;int b=(int)a;float u=a-b;b%=B;int b1=(b+1)%B;
  int x0=(int)floorf(X),y0=(int)floorf(Y);float p=X-x0,q=Y-y0;for(int j=0;j<2;j++)for(int k=0;k<2;k++){int xx=x0+k,yy=y0+j;if(xx<0||yy<0||xx>=C||yy>=C)continue;float w=m*(k?p:1-p)*(j?q:1-q);float*z=o+(yy*C+xx)*B;z[b]+=w*(1-u);z[b1]+=w*u;}}
 float z=0;for(int i=0;i<D;i++){o[i]=sqrtf(o[i]);}for(int i=0;i<D;i++)z+=o[i]*o[i];z=1/(sqrtf(z)+1e-6f);for(int i=0;i<D;i++)o[i]*=z;}
void descs(const float*f,int n,const float*p,int k,float*o){for(int i=0;i<k;i++)desc(f,n,p[4*i],p[4*i+1],p[4*i+2],p[4*i+3],o+i*D);}
