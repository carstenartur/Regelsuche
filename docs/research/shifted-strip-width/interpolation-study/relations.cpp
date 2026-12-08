// Simultaneous polynomial interpolation over F_p. Each step retains a basis of
// the entire module satisfying all windows seen so far, with distinct leading positions.
// g++ -O3 -std=c++17 relations.cpp -o relations
#include <algorithm>
#include <cstdint>
#include <fstream>
#include <iostream>
#include <limits>
#include <sstream>
#include <stdexcept>
#include <vector>

using V=std::vector<int>;
using Row=std::vector<V>;
#include "field.hpp"
int inverse(int a) {
    int b=prime-2,r=1;
    while(b) {
        if(b&1) r=mul(r,a);
        a=mul(a,a);
        b/=2;
    }
    return r;
}
int evaluate(const V& polynomial,int n) {
    int v=0;
    for(auto i=polynomial.rbegin();i!=polynomial.rend();++i) v=add(mul(v,n),*i);
    return v;
}
int discrepancy(const Row& row,const V& seq,int n) {
    int x=0;
    for(int j=0;j<int(row.size());++j) x=add(x,mul(evaluate(row[j],n),seq[n+j]));
    return x;
}
V read(const char* path,int height) {
    V a(1,0);
    std::ifstream in(path);
    for(std::string line;std::getline(in,line);) {
        std::istringstream row(line);
        int n,el=0;
        if(!(row>>n) || n!=int(a.size())) throw std::invalid_argument("missing width");
        for(int j=4;j<=height;++j) if(!(row>>el)) throw std::invalid_argument("missing column");
        a.push_back(el);
    }
    return a;
}
void solve(const V& a,int order,int train,const std::string& path) {
    int cols=order+1;
    std::vector<Row> basis(cols,Row(cols,V{0}));
    V degrees(cols,0),deltas(cols);
    for(int i=0;i<cols;++i) basis[i][i][0]=1;
    for(int n=1;n+order<=train;++n) {
        int pivot=-1;
        for(int i=0;i<cols;++i) {
            deltas[i]=discrepancy(basis[i],a,n);
            if(deltas[i] && (pivot<0 || degrees[i]<degrees[pivot])) pivot=i;
        }
        if(pivot<0) continue;
        int inv=inverse(deltas[pivot]);
        for(int i=0;i<cols;++i) {
            if(i==pivot || !deltas[i]) continue;
            int c=mul(deltas[i],inv);
            for(int j=0;j<cols;++j) {
                auto& dest=basis[i][j];
                const auto& src=basis[pivot][j];
                for(int d=0;d<=degrees[pivot];++d) dest[d]=sub(dest[d],mul(c,src[d]));
            }
        }
        for(auto& col:basis[pivot]) {
            col.push_back(0);
            for(int j=degrees[pivot]+1;j>0;--j) col[j]=sub(col[j-1],mul(n,col[j]));
            col[0]=sub(0,mul(n,col[0]));
        }
        ++degrees[pivot];
    }
    int d=*std::min_element(degrees.begin(),degrees.end());
    std::cout<<"order "<<order<<" min-degree "<<d<<" basis";
    for(int degree:degrees) std::cout<<' '<<degree;
    std::cout<<'\n';
    for(int i=0;i<cols;++i) {
        if(cols*(degrees[i]+1)>train-order) continue;
        const auto& row=basis[i];
        int bad=0;
        for(int n=1;n+order< int(a.size());++n) {
            if(discrepancy(row,a,n)) {
                if(n+order<=train) throw std::runtime_error("training check failed");
                ++bad;
            }
        }
        std::cout<<" candidate "<<order<<' '<<degrees[i]<<" pivot "<<i<<" bad-holdouts "<<bad<<" of "<<a.size()-1-train<<'\n';
        if(!bad) {
            std::ofstream out(path+"-"+std::to_string(order)+"-"+std::to_string(i)+".tsv");
            for(const auto& col:row) {
                for(unsigned j=0;j<col.size();++j) out<<(j?" ":"")<<col[j];
                out<<'\n';
            }
        }
    }
}
int main(int argc,char** argv) {
    if(argc==8) set_field(std::stoi(argv[7]),0);
    if(argc!=7 && argc!=8) {
        std::cerr<<"usage: relations table height train-width first-order last-order output-prefix\n";
        return 2;
    }
    V a=read(argv[1],std::stoi(argv[2]));
    int train=std::stoi(argv[3]);
    if(train>=int(a.size()) || train>=prime) return 2;
    for(int r=std::stoi(argv[4]);r<=std::stoi(argv[5]);++r)
        solve(a,r,train,argv[6]);
}
