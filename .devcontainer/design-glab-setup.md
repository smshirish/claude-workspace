# Design: GitLab CLI in the Dev Container

## Overview

Install the GitLab CLI (`glab`) from a Dev Container `postStartCommand`, not
from the Dockerfile. Keep the GitHub CLI (`gh`) and GitLab CLI (`glab`) as
separate tools: `gh` operates on GitHub, while `glab` operates on GitLab.

## Components

- `.devcontainer/devcontainer.json`
  - Add an idempotent `postStartCommand`: check whether `glab` is on `PATH`;
    only if missing, run `sudo apt-get update` and `sudo apt-get install -y
    glab`.
  - This avoids changing the Dockerfile or re-downloading package indexes on
    every start after `glab` is installed in the current container.
- `.devcontainer/README.md`
  - Document that `glab` is installed on startup when absent.

## Data flow / behaviour

1. The Dev Container starts as `node` and checks whether `glab` exists.
2. If missing, the command uses passwordless `sudo` to install Debian's
   `glab` package.
3. Subsequent starts skip installation as long as the CLI remains installed
   in the container.
4. Users authenticate separately with `glab auth login` for interactive
   setup. In automated environments, provide a GitLab token through the
   environment's secret mechanism (for example `GITLAB_TOKEN`); never put a
   token in the devcontainer configuration or repository.

The existing in-session `gh` installation is not part of this design and is
not persisted by rebuilding the image. Configure `gh` authentication
independently when GitHub CLI access is needed.

## Test approach

- Reopen/restart the Dev Container and run `glab --version` as `node`.
- Confirm `glab auth status` reports unauthenticated before login and reports
  the configured GitLab host after `glab auth login`.
- Confirm `gh --version` remains available if GitHub CLI is included in the
  image by a separate change.

## Risks / open questions

- Debian repository package versions can change over time. Pin the package
  version only if reproducible CLI versions become a requirement.
- Installing `glab` does not configure GitLab authentication or select a
  GitLab host. Users must authenticate when they need to interact with one.
- Installing on first start requires network access to the configured Debian
  package repositories and adds package-install time to that startup.

## Related ADRs

- None
