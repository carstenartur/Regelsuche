import sys, traceback
from pathlib import Path
sys.path.insert(0,'experiment')
import evaluate_model,adapter
noise=float(sys.argv[1])
for path in sys.argv[2:]:
    try:
        evaluate_model.evaluate_model(dataset=path,results_path='results-'+str(noise),random_state=20261222,
                        est_name='RegelsucheSparse',est=adapter.Candidate(),model=adapter.model,algorithm=adapter,
                        target_noise=noise,max_train_samples=256,scale_x=False,scale_y=False)
    except Exception as e:
        print(path,file=sys.stderr)
        traceback.print_exc()
