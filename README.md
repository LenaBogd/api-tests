# Task 100: Final Task

**Deadline:** 1 day

## Prerequisites

- [GitHub Actions documentation](https://docs.github.com/en/actions/writing-workflows)
- [GitHub Actions: Introduction to CI/CD (video)](https://www.youtube.com/watch?v=e0A2hDObLmg)

## Task description

1. Use a GitHub account and grant the trainer collaborator access to the repository.
2. Create a repository containing the existing automated API tests.
3. Set up a GitHub Actions workflow on `ubuntu-latest`.
4. Pull and run `coherentsolutions/rest-training:2.0` on port 8082.
5. Check out the code, set up Java and Maven, build the test framework, run the tests against the API, and publish the HTML test report.
6. Run the Apache HttpClient implementation until all tests pass, then switch the HTTP implementation to RestAssured and run the same tests until all pass.
7. Create a pull request with links to both green workflow runs in this README.

## Pipeline

The workflow is defined in [`.github/workflows/api-tests.yml`](.github/workflows/api-tests.yml). It uses Java 17 and Maven on an Ubuntu runner, starts the API Docker image on port 8082, runs 25 JUnit tests, generates an Allure HTML report, and uploads that report as a workflow artifact.

The OAuth credentials are supplied through the repository Actions secrets `OAUTH_CLIENT_ID` and `OAUTH_CLIENT_SECRET`. They are not stored in the repository.

## Green workflow results

- [Apache HttpClient run: 25 passed, 0 failed](https://github.com/LenaBogd/api-tests/actions/runs/51955884927)
- [RestAssured run: 25 passed, 0 failed](https://github.com/LenaBogd/api-tests/actions/runs/51961822187)

Both runs use the `coherentsolutions/rest-training:2.0` image. Earlier findings in [Bugs.md](Bugs.md) describe a different local API run from previous tasks.
