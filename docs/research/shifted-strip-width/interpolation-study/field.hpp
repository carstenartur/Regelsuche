// Barrett reduction for residues of a runtime-selected prime below 2^31.
#pragma once
#include <cstdint>
#include <stdexcept>
inline int prime=998244353;
inline int generator=3;
inline uint64_t reciprocal=UINT64_MAX/998244353;
inline void set_field(int p,int g) {
    if(p<3 || !(p&1)) throw std::invalid_argument("an odd prime is required");
    prime=p;
    generator=g;
    reciprocal=UINT64_MAX/uint64_t(p);
}
inline int add(int a,int b) { return a>=prime-b ? a-(prime-b) : a+b; }
inline int sub(int a,int b) { return a<b ? a+(prime-b) : a-b; }
inline int mul(int a,int b) {
    uint64_t product=uint64_t(a)*b;
    uint64_t quotient=(static_cast<__uint128_t>(product)*reciprocal)>>64;
    uint64_t residue=product-quotient*prime;
    return int(residue>=uint64_t(prime) ? residue-prime : residue);
}
