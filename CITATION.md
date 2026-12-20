# Citation

If you use **Regelsuche** in research, teaching, software-engineering studies, mathematical exploration, or derived tools, please cite the archived software release and the repository.

## Research Resource Identifier

SciCrunch-approved resource citation: **Regelsuche, RRID:SCR_029478** ([resource resolver](https://scicrunch.org/resolver/SCR_029478)). Include the RRID alongside the DOI of the exact software release used. The RRID identifies the resource across versions and does not imply scientific validation.

## Archived software

The [software concept DOI](https://doi.org/10.5281/zenodo.20951899) covers all
archived releases and resolves to the latest archived version. Use this link
for the project archive and its README badge. For reproducibility, cite the
version-specific DOI of the release actually used.

Archived release **0.5.5**: Carsten Hammer. **Regelsuche**. 2026. Zenodo.
[Regelsuche 0.5.5](https://doi.org/10.5281/zenodo.25141550).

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

## AI-use and review provenance

Generative AI tools contributed substantially to this project. Artifact-specific provenance is undocumented where no supporting record exists. Automated verification is not independent human review.
See the [AI-use and evidence policy](docs/ai-use.md) for the distinction between
AI-assisted development, mathematical derivation and writing, autonomous execution,
automated verification and independent review. This current-source disclosure does
not revise the metadata of any archived release.

## Related work

The [Silverbox technical report 2.1](https://doi.org/10.5281/zenodo.25253704) documents a reproduction check of the original workflow on Regelsuche 0.5.5. The v2 results use the source revision in the report. [Sandbox 1.3.12](https://doi.org/10.5281/zenodo.25217407) embeds the 0.5.5 SDK. [Fresnel 0.1.9](https://doi.org/10.5281/zenodo.25124152) used the earlier SDK preview 0.5.5-preview.2.

[Audio Analyzer 0.1.0](https://doi.org/10.5281/zenodo.25135591) used SDK 0.5.5-preview.3. Its [pinned Maven archive](https://github.com/carstenartur/Regelsuche/tree/9138b62f93bc3d7d07f7c9f567021cccb3f15186/maven) identifies the implementation used for the listening experiment.

## Release verification

Run `mvn -pl maven-build-contract -am -Dtest=MavenCitationTest test` from the repository root. The check uses reviewed identifiers offline. When changing a dependency or citation, verify its version on Zenodo, then update the Maven test, both citation files, README and .zenodo.json together. Keep historical references tied to their original versions. After publication check the new version DOI before adding it to the archive list.
