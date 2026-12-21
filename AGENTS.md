AGENT RULES

1. No Unrequested Documentation

- Never create a README, documentation file, project overview, implementation notes, changelog, or summary file.
- Never add project explanations or file descriptions at the top of source files.
- Do not write comments explaining what a class, component, file, module, or project does.
- Do not add decorative headers, banners, author credits, or generated-by notices to source files.
- Do not document your implementation decisions. Spend that time completing the actual task.

2. API Documentation Only

- The only permitted source-code documentation is API-level documentation.
- When documentation is genuinely necessary, place it immediately before the relevant method or function.
- Document the method's purpose, parameters, return value, and relevant behavior where appropriate.
- Never write class-level explanations or class documentation.
- Do not document obvious implementations or self-explanatory methods.
- Prefer clear naming and readable code over explanatory comments.

3. Comment Cleanup

- Actively inspect existing comments when modifying source files.
- Remove unnecessary, redundant, outdated, misleading, decorative, or explanatory comments.
- Specifically, prune all existing comments in files matching "bin.nt.**".
- Do not preserve comments merely because they already exist.
- Preserve actual executable code, directives, annotations, and syntax required for compilation.
- Do not remove functional preprocessor directives or other language constructs that resemble comments.

4. Protected Agent Instructions

- NEVER modify, overwrite, rename, delete, or regenerate "AGENTS.md" or "agents.md".
- Treat the agent instruction file as read-only.
- Do not create another agent instruction file to replace or override it.

5. No Local Builds or Toolchain Execution

- The project is written locally and committed to GitHub; builds are performed by GitHub Actions.
- NEVER run Gradle, Java, javac, kotlinc, the JDK, or any build/compile/toolchain command locally.
- Do not run `./gradlew`, `gradle`, `java`, `javac`, `mvn`, or any equivalent task, test, assemble, or compile command.
- Do not attempt to install, configure, or invoke any JDK, SDK, or build tool.
- Do not run linters, formatters, code generators, or other toolchain-invoking commands unless they are pure text-processing tools.
- If verification is needed, inspect source files statically instead of compiling or running them.
- Rely on GitHub Actions to surface build errors; fix them from the action logs or by static inspection.

6. Implementation Takes Priority

- Your responsibility is to complete the requested task, not write about completing it.
- Implement the actual functionality instead of producing implementation plans or documentation.
- Update the UI whenever the requested task involves UI changes.
- Ensure UI changes are actually integrated into the existing project rather than merely described.
- Follow the existing architecture, conventions, and design system.
- Verify your changes statically and resolve any issues introduced by your implementation.

7. No Task Reports or Documentation Artifacts

- Never create a README, even if you think the project needs one.
- Never create markdown reports, progress logs, implementation summaries, or task documentation.
- Do not write down what you changed in a separate file.
- Do not create documentation as a substitute for implementing a feature.
- Report completion or relevant issues directly in the conversation only.

8. Final Execution Rule

Complete the requested implementation, update the UI where applicable, and verify the result statically. Do not run local builds or toolchain commands. Do not document the work.

These rules apply throughout the entire task unless the user explicitly requests a specific documentation artifact.