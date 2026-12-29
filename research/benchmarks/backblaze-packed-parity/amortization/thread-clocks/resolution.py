import os,time
print("Linux USER_HZ",os.sysconf('SC_CLK_TCK'))
for label,value in [('Linux CPUCLOCK_VIRT, calling thread',-3),('Linux CPUCLOCK_SCHED, calling thread',-2),('CLOCK_THREAD_CPUTIME_ID',time.CLOCK_THREAD_CPUTIME_ID)]:
    print(label, round(time.clock_getres(value)*1e9),'ns')
