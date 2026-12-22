from pathlib import Path
src=Path('repo/docs/research/structure-reconstruction-20261220/erbench_panel.py').read_text()
src=src[:src.index('development =')] + """
development=False
eligible=set(groups)-prior-set(main)
used=set(sorted(eligible,key=lambda k:digest("structure-external-20261220:"+k))[:64])
selected=sorted(eligible-used,key=lambda k:digest("frozen-20261222-v1:"+k))[:128]
seeds=(2026122201,)
root=Path('holdout')
labels={}
""" + src[src.index("root.mkdir()"):].replace('        item = dict','        labels[str(root/key)]=ex["expression"]\n        item = dict')
exec(src)
Path("fresh.json").write_text(json.dumps(labels))
Path("fresh.list").write_text("".join(f"{k}\t{k}.train\t{k}.external\n" for k in sorted(labels)))
