# Citation

If you use **Regelsuche** in research, teaching, software-engineering studies, mathematical exploration, or derived tools, please cite the archived software release and the repository.

## Archived software

The [software concept DOI](https://doi.org/10.5281/zenodo.20951899) covers all
archived releases and resolves to the latest archived version. Use this link
for the project archive and its README badge. For reproducibility, cite the
version-specific DOI of the release actually used.

Archived release **0.5.5**: Carsten Hammer. **Regelsuche**. 2026. Zenodo.
[DOI: 10.5281/zenodo.25141550](https://doi.org/10.5281/zenodo.25141550).

## Development citation

Carsten Hammer. **Regelsuche**. Version 0.5.6-SNAPSHOT. 2026. Software. GitHub repository: https://github.com/carstenartur/Regelsuche

For an archived release, prefer its version-specific Zenodo citation and keep the GitHub repository URL as the code source. The template below describes the development version.

## BibTeX template

```bibtex
@software{hammer_regelsuche_2026,
  author       = {Hammer, Carsten},
  orcid        = {https://orcid.org/0009-0005-1047-6381},
  title        = {Regelsuche},
  version      = {0.5.6-SNAPSHOT},
  publisher    = {GitHub and Zenodo},
  url          = {https://github.com/carstenartur/Regelsuche},
  license      = {MIT}
}
```

## Author identifier

Carsten Hammer's ORCID iD is [https://orcid.org/0009-0005-1047-6381](https://orcid.org/0009-0005-1047-6381).

## What to cite

- Cite the **version-specific Zenodo DOI** for the archived release used.
- Use the **concept DOI** for the software archive across releases.
- Cite the **GitHub repository** when referring to the active development version.
- Cite specific commits or release tags when reproducibility depends on the exact implementation state.

The development-version template above is not evidence that the current SNAPSHOT has
been archived. For a numerical result, cite the immutable version actually used and its
specific archival DOI when verified; keep the commit and artifact hashes in the
reproduction record. A later release does not change the software identity of an older
experiment.

## Credit for adopted methods

Citing Regelsuche does not replace citation of the methods it implements. Follow the
[scientific provenance convention](docs/research/method-provenance.md) and use the
[method bibliography](docs/research/references.bib). Name the relevant original paper,
the adopted mechanism and the implementation's assumptions in the associated methods
section. The software DOI field identifies Regelsuche, not a paper by another author.
