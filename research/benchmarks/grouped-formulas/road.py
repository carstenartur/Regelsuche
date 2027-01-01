from prepare import put
import numpy as np
import traffic
x,y,dates=traffic.load()
tr=dates<traffic.VALID
te=dates>=traffic.TEST
va=~(tr|te)
g=(dates.astype('datetime64[D]')-traffic.TEST.astype('datetime64[D]')).astype(int)//7
put('traffic',1,x,y,g,*map(np.flatnonzero,(tr,va,te)),g,dates.astype('datetime64[M]').astype(int)%12+1)
