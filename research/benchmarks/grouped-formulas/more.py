import numpy as np
from prepare import put,grouped
import sweden,grind
x,y,dates,archived,best=sweden.load()
tr=dates<sweden.VALID_START
te=dates>=sweden.TEST_START
va=~(tr|te)
g=dates.astype('datetime64[M]').astype(int)
put('sweden',1,x,y,g,*map(np.flatnonzero,(tr,va,te)),g,dates.astype('datetime64[Y]').astype(int)+1970)
grouped('grind',*grind.load())
