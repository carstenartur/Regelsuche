// Benchmark one exact endpoint of A181196. The winding determinant is the repository's
// independent C++ implementation. Both methods return an mpz_class in this process.
// src=docs/research/shifted-strip-width
// c++ -O3 -DNDEBUG -std=c++17 -I"$src/interpolation-study" exact_endpoint.cpp -lgmpxx -lgmp -lcrypto -o exact_endpoint
// taskset -c 4 ./exact_endpoint "$src" 5 32 128 512 1024
//
// Recorded table (8 December 2026): Linux x86_64 6.18.64, Debian 13, AMD EPYC 9V74, one thread pinned
// to logical CPU 4, GCC 14.2.0, GMP 6.3.0, OpenSSL 3.5.10. Source of widths.cpp and
// the two operators: Regelsuche 5c22a3fe437fd688083cd247ac6f6897fa68ac1c.
// Compare a fresh single endpoint (neither method reuses answers from smaller widths).
// The recurrence reads decimal coefficients and starts with its prescribed initial
// values; the direct method freshly chooses primes and CRT inverses and calls count()
// only for the target width, rebuilding factorial tables per prime and reconstructing
// the full integer. Setup is repeated for each trial, with warm filesystem pages.
// One warm-up pair is discarded. Five measured pairs alternate order. Times in ms
// are process CPU except the explicit wall-clock columns. Setup, solve and their
// actual sum up to the returned integer are summarized separately by medians; release
// of the reusable plan/operator follows that timestamp. Q1 and Q3 are the
// second and fourth of the five ordered solve times. Ratios divide direct by scalar.
// Both outputs are compared in every pair; each row hashes ASCII decimal plus LF.
// Compilation, finding/proving the operator, and hashing are outside evaluation.
// These timings quantify reuse of a known rule, not the cost of first discovering it.
#include <chrono>
#include <ctime>
#include <deque>
#include <fstream>
#include <iomanip>
#include <sstream>
#include <string>
#include <gmpxx.h>
#include <openssl/sha.h>
#define main winding_command_line_entry
#pragma GCC diagnostic push
#pragma GCC diagnostic ignored "-Wreturn-type"
#include "widths.cpp"
#pragma GCC diagnostic pop
#undef main

using Clock = std::chrono::steady_clock;
using Integer = mpz_class;
using Operator = std::vector<std::vector<Integer>>;

double milliseconds(Clock::time_point a, Clock::time_point b) {
    return std::chrono::duration<double, std::milli>(b - a).count();
}

Operator read_operator(const std::string& directory, int height) {
    std::ifstream in(directory + (height == 8 ? "/eight-operator.tsv" : "/nine-operator.tsv"));
    std::string line, token;
    if (!std::getline(in, line) || line != "lag\tcoefficients_constant_first")
        throw std::runtime_error("unexpected operator header");
    Operator result;
    while (std::getline(in, line)) {
        std::istringstream row(line);
        if (!std::getline(row, token, '\t') || std::stoi(token) != int(result.size()))
            throw std::runtime_error("missing lag");
        result.emplace_back();
        while (std::getline(row, token, ',')) result.back().emplace_back(token, 10);
        if (result.back().size() != (height == 8 ? 148 : 306)) throw std::runtime_error("wrong degree");
    }
    if (result.size() != (height == 8 ? 7 : 9)) throw std::runtime_error("wrong order");
    return result;
}

Integer recurrence(const Operator& op, int height, int width) {
    std::vector<std::string> seeds = height == 8 ?
        std::vector<std::string>{"1","1","128","195025","1546100352","40820345224064"} :
        std::vector<std::string>{"1","1","256","1136689","34293030016","4243729567634176",
                                 "1562998915785444034816","1370391973012218579798432209"};
    std::deque<Integer> window;
    for (const auto& s : seeds) window.emplace_back(s, 10);
    if (width <= int(window.size())) return window[width-1];
    Integer numerator, weight, next, remainder;
    for (int n = 1; n <= width-int(seeds.size()); ++n) {
        numerator = 0;
        for (size_t j = 0; j < op.size(); ++j) {
            weight = op[j].back();
            for (auto k = op[j].rbegin()+1; k != op[j].rend(); ++k) {
                mpz_mul_ui(weight.get_mpz_t(), weight.get_mpz_t(), n);
                mpz_add(weight.get_mpz_t(), weight.get_mpz_t(), k->get_mpz_t());
            }
            if (j < window.size()) mpz_submul(numerator.get_mpz_t(), weight.get_mpz_t(), window[j].get_mpz_t());
        }
        mpz_tdiv_qr(next.get_mpz_t(), remainder.get_mpz_t(), numerator.get_mpz_t(), weight.get_mpz_t());
        if (remainder != 0 || next <= 0) throw std::runtime_error("invalid recurrence continuation");
        window.pop_front();
        window.push_back(next);
    }
    return window.back();
}

struct Field {int modulus, root, inverse_prefix;};
using Plan = std::vector<Field>;

Plan make_plan(int height, int width) {
    int length = 1;
    while (length < 2*width-1) length *= 2;
    if (length == 1) length = 2;
    // Every shifted-strip linear extension is a rectangular-tableau linear extension:
    // advancing column j of any later row requires at least column j in its predecessor.
    // The rectangular hook formula gives a tighter a priori CRT cutoff than h^(hn).
    Integer bound, temporary, denominator = 1, product = 1;
    mpz_fac_ui(bound.get_mpz_t(), height*width);
    for (int j=0; j<height; ++j) {
        mpz_fac_ui(temporary.get_mpz_t(),j);
        bound *= temporary;
        mpz_fac_ui(temporary.get_mpz_t(),width+j);
        denominator *= temporary;
    }
    mpz_divexact(bound.get_mpz_t(),bound.get_mpz_t(),denominator.get_mpz_t());
    Plan fields;
    for (int k = 1000000000/length; product <= bound; --k) {
        int p = k*length+1;
        if (p <= (height+3)*width+10) throw std::runtime_error("insufficient NTT primes");
        Integer test(p);
        // GMP returns 2 only for a proven prime (all candidates here are below 2^30).
        if (mpz_probab_prime_p(test.get_mpz_t(), 25) != 2) continue;
        set_field(p, 1);
        int root = 2;
        while (power(root, (p-1)/2) != p-1) ++root;
        int inverse = power(mpz_fdiv_ui(product.get_mpz_t(), p), p-2);
        fields.push_back({p, root, inverse});
        product *= p;
    }
    return fields;
}

Integer winding(const Plan& fields, int height, int width) {
    Integer value = 0, product = 1;
    for (const auto& field : fields) {
        set_field(field.modulus, field.root);
        Factorials factorials((height+3)*width+10);
        const int observed = count(width, height, factorials)[height];
        const int previous = mpz_fdiv_ui(value.get_mpz_t(), field.modulus);
        const int correction = mul(sub(observed, previous), field.inverse_prefix);
        mpz_addmul_ui(value.get_mpz_t(), product.get_mpz_t(), correction);
        product *= field.modulus;
    }
    return value;
}

struct Sample {double setup, solve, total, wall_total;};

double cpu_milliseconds() {
    timespec stamp{};
    if (clock_gettime(CLOCK_PROCESS_CPUTIME_ID, &stamp)) throw std::runtime_error("process CPU clock");
    return 1000.0*stamp.tv_sec + 0.000001*stamp.tv_nsec;
}

template<typename Prepare, typename Evaluate>
Sample trial(Prepare prepare, Evaluate evaluate, Integer& out) {
    const auto wall_start = Clock::now();
    const double start = cpu_milliseconds();
    auto state = prepare();
    const double ready = cpu_milliseconds();
    out = evaluate(state);
    const double end = cpu_milliseconds();
    return {ready-start, end-ready, end-start, milliseconds(wall_start,Clock::now())};
}

double quantile(std::vector<Sample> samples, double Sample::*part, size_t index) {
    std::sort(samples.begin(),samples.end(),[&](const Sample& a,const Sample& b){return a.*part < b.*part;});
    return samples.at(index).*part;
}

std::string digest(const std::string& data) {
    unsigned char hash[SHA256_DIGEST_LENGTH];
    SHA256(reinterpret_cast<const unsigned char*>(data.data()), data.size(), hash);
    std::ostringstream result;
    for (unsigned char c : hash) result << std::hex << std::setw(2) << std::setfill('0') << int(c);
    return result.str();
}

void benchmark(const std::string& directory, int height, int width, int repeats) {
    std::vector<Sample> scalar, direct;
    Integer a, b;
    size_t fields = 0;
    for (int i = 0; i <= repeats; ++i) {
        auto run_scalar = [&] {return trial([&]{return read_operator(directory,height);},
                                 [&](const auto& op){return recurrence(op,height,width);},a);};
        auto run_direct = [&] {return trial([&]{return make_plan(height,width);}, [&](const auto& plan){
                                 fields=plan.size(); return winding(plan,height,width);},b);};
        Sample rec, crt;
        if (i%2 == 0) {rec=run_scalar(); crt=run_direct();}
        else {crt=run_direct(); rec=run_scalar();}
        if (a != b) throw std::runtime_error("unequal exact integers");
        if (i) {scalar.push_back(rec); direct.push_back(crt);}
    }
    const std::string decimal = a.get_str();
    std::cout << height << '\t' << width << '\t' << fields << '\t' << decimal.size() << '\t'
              << digest(decimal+"\n") << std::fixed << std::setprecision(3);
    for (const auto& v : {scalar,direct}) {
        std::cout << '\t' << quantile(v,&Sample::setup,repeats/2) << '\t' << quantile(v,&Sample::solve,repeats/2)
                  << '\t' << quantile(v,&Sample::total,repeats/2)
                  << '\t' << quantile(v,&Sample::solve,repeats/4) << '\t' << quantile(v,&Sample::solve,3*repeats/4)
                  << '\t' << quantile(v,&Sample::wall_total,repeats/2);
    }
    std::cout << '\t' << quantile(direct,&Sample::solve,repeats/2)/quantile(scalar,&Sample::solve,repeats/2)
              << '\t' << quantile(direct,&Sample::total,repeats/2)/quantile(scalar,&Sample::total,repeats/2) << std::endl;
}

int main(int argc, char** argv) {
    if (argc < 4) throw std::invalid_argument("expected operator-directory odd-repeat-count widths...");
    const int repeats = std::stoi(argv[2]);
    if (repeats<3 || repeats%2==0) throw std::invalid_argument("use an odd repeat count >=3");
    std::cout << "height\twidth\tprimes\tdigits\tsha256_decimal_lf\trec_setup_ms\trec_solve_ms\trec_total_ms\trec_q1_solve_ms\trec_q3_solve_ms\trec_total_wall_ms"
                 "\tdirect_setup_ms\tdirect_solve_ms\tdirect_total_ms\tdirect_q1_solve_ms\tdirect_q3_solve_ms\tdirect_total_wall_ms\tsolve_ratio\ttotal_ratio" << std::endl;
    for (int i=3;i<argc;++i) {
        const int n=std::stoi(argv[i]);
        if (n<1 || n>100000) throw std::invalid_argument("width outside supported range 1:100000");
        for (int h : {8,9}) benchmark(argv[1], h, n, repeats);
    }
}
