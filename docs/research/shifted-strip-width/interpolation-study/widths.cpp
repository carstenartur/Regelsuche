// Replay the factorial determinant through its rank-one graded commutator.
// g++ -O3 -std=c++17 widths.cpp -o widths
#include <algorithm>
#include <cstdint>
#include <iostream>
#include <stdexcept>
#include <vector>

using V = std::vector<int>;
#include "field.hpp"
int power(int a,int b) {
    int r=1;
    while(b) {
        if(b&1) r=mul(r,a);
        a=mul(a,a);
        b/=2;
    }
    return r;
}

void transform(V& a, bool inverse) {
    int n=a.size();
    if((prime-1)%n) throw std::invalid_argument("NTT length");
    for(int i=1,j=0;i<n;++i) {
        int k=n/2;
        while(j&k) { j^=k; k/=2; }
        j^=k;
        if(i<j) std::swap(a[i],a[j]);
    }
    for(int block=2;block<=n;block*=2) {
        int root=power(generator,(prime-1)/block);
        if(inverse) root=power(root,prime-2);
        for(int start=0;start<n;start+=block) {
            int w=1;
            for(int j=0;j<block/2;++j) {
                int x=a[start+j],y=mul(a[start+j+block/2],w);
                a[start+j]=add(x,y); a[start+j+block/2]=sub(x,y);
                w=mul(w,root);
            }
        }
    }
    if(inverse) {
        int inv=power(n,prime-2);
        for(int& v:a) v=mul(v,inv);
    }
}

struct Factorials {
    V f,fi,inv;
    explicit Factorials(int top) : f(top+1,1),fi(top+1,1),inv(top+1,0) {
        if(top>=prime) throw std::invalid_argument("factorial range");
        for(int i=1;i<=top;++i) f[i]=mul(f[i-1],i);
        fi[top]=power(f[top],prime-2);
        for(int i=top;i>=1;--i) {
            fi[i-1]=mul(fi[i],i); inv[i]=mul(fi[i],f[i-1]);
        }
    }
    int fall(int t,int m) const {return mul(f[t],fi[t-m]);}
};

// Nodes are a consecutive interval of size m, optionally followed by e.
V determinant(int n,int a,int m,int e,int order,const Factorials& fac) {
    int size=m+(e>=0);
    V points(size),denominv(size),logder(order+1),d(order+1,1);
    int base=1,step=2*n,signPower=1;
    for(int i=0;i<m;++i) {
        points[i]=a+i;
        denominv[i]=mul(fac.fi[i],fac.fi[m-1-i]);
        if((m-1-i)&1) denominv[i]=sub(0,denominv[i]);
        if(e>=0) denominv[i]=sub(0,mul(denominv[i],fac.inv[e-points[i]]));
        base=mul(base,mul(fac.f[i],fac.fi[a+i]));
    }
    if(e>=0) {
        points[m]=e;
        int vand=fac.fall(e-a,m);
        denominv[m]=mul(fac.fi[e-a],fac.f[e-a-m]);
        base=mul(base,mul(vand,fac.fi[e]));
    }
    int N=1;
    while(N<2*m-1) N*=2;
    std::vector<V> u(order+1,V(size)),v(order+1,V(size)),kernel(order),images(order);
    for(int j=1;j<=order;++j) {
        int t=j*step;
        for(int i=0;i<size;++i) {
            int x=points[i];
            int prod=fac.fall(x+t-a,m);
            if(e>=0) prod=mul(prod,x+t-e);
            u[j][i]=mul(mul(fac.f[x],fac.fi[x+t]),mul(prod,denominv[i]));
        }
        if(j<order) {
            kernel[j]=V(N);
            for(int gap=1-m;gap<m;++gap) kernel[j][(gap+N)%N]=fac.inv[t+gap];
            transform(kernel[j],false);
        }
    }
    for(int k=1;k<=order;++k) {
        v[k]=u[k];
        for(int j=1;j<k;++j) {
            V dots(N);
            for(int i=0;i<N;++i) dots[i]=mul(kernel[j][i],images[k-j][i]);
            transform(dots,true);
            int t=j*step;
            if(e>=0) {
                int de=mul(v[k-j][m],fac.inv[t]);
                for(int i=0;i<m;++i) {
                    dots[i]=add(dots[i],mul(v[k-j][m],fac.inv[t+points[i]-e]));
                    de=add(de,mul(v[k-j][i],fac.inv[t+e-points[i]]));
                }
                v[k][m]=sub(v[k][m],mul(u[j][m],de));
            }
            for(int i=0;i<m;++i) v[k][i]=sub(v[k][i],mul(u[j][i],dots[i]));
        }
        int sum=0;
        for(int el:v[k]) sum=add(sum,el);
        logder[k]=mul(sum,fac.inv[step]);
        if(k<order) {
            images[k]=V(N);
            std::copy_n(v[k].begin(),m,images[k].begin());
            transform(images[k],false);
        }
        sum=0;
        for(int j=1;j<=k;++j) sum=add(sum,mul(logder[j],d[k-j]));
        d[k]=mul(fac.inv[k],sum);
    }
    for(int k=1;k<=order;++k) {
        signPower=mul(signPower,n%2 ? 4 : prime-4);
        d[k]=mul(d[k],mul(base,signPower));
    }
    return d;
}

V count(int n,int h,const Factorials& fac) {
    V result(h+1,1);
    if(n==1) return result;
    V a=determinant(n,0,n-1,-1,h/2,fac);
    V b=determinant(n,1,n,-1,(h-1)/2,fac);
    V c=determinant(n,0,n-1,2*n-1,(h-1)/2,fac);
    V norm(h+1,1);
    norm[1]=fac.fi[n];
    for(int i=2;i<=h;++i) {
        int x=i%2 ? add(b[i/2],c[i/2]) : a[i/2];
        for(int j=1;j<i;++j) {
            int prod=mul(norm[j],norm[i-j]);
            x=(!(i%2) && j%2) ? add(x,prod) : sub(x,prod);
        }
        norm[i]=mul(x,fac.inv[2]);
        result[i]=mul(norm[i],fac.f[i*n]);
    }
    return result;
}

int main(int argc,char** argv) {
    if(argc==5 || argc==6) set_field(std::stoi(argv[3]),std::stoi(argv[4]));
    int limit=argc>1 ? std::stoi(argv[1]) : 1600;
    int h=argc>2 ? std::stoi(argv[2]) : 8;
    int first=argc==6 ? std::stoi(argv[5]) : 1;
    if(limit<1||h<2||first<1||first>limit) return 1;
    Factorials fac((h+3)*limit+10);
    for(int n=first;n<=limit;++n) {
        V v=count(n,h,fac);
        std::cout<<n;
        for(int i=4;i<=h;++i) std::cout<<'\t'<<v[i];
        std::cout<<'\n';
    }
}
