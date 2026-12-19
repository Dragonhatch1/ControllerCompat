# Minecraft Mod Development Instructions

## 1. Development Environment

- Minecraft Version: 1.7.10
- Mod Loader: Minecraft Forge
- Programming Language: Java
- Build System: Gradle
- IDE: IntelliJ IDEA Community Edition
- Java Version: Follow the project's existing configuration.
- Modding References: GTNH ExampleMod and decompiled Minecraft 1.7.10 source.

## 2. Reference Material

Always ask on startup which computer I am working from. Reference Material Location depends on the computer. 1 for Main PC, 2 for Laptop.
Use the following local references when appropriate:

When on Laptop:
- Decompiled Minecraft 1.7.10 source: C:\Users\User\Desktop\ClaudeReferences\minecraft-src
- GTNH ExampleMod: C:\Users\User\Desktop\ClaudeReferences\ExampleMod1.7.10-master
- Controlling: C:\Users\User\Desktop\ClaudeReferences\Controlling-master

When on Main PC:
- Decompiled Minecraft 1.7.10 source: C:\Users\drago\Desktop\ClaudeReferences\minecraft-src
- GTNH ExampleMod: C:\Users\drago\Desktop\ClaudeReferences\ExampleMod1.7.10-master
- Controlling: C:\Users\drago\Desktop\ClaudeReferences\Controlling-master

Reference guidelines:
- Consult vanilla Minecraft source when investigating existing Minecraft functionality.
- Consult GTNH ExampleMod for project structure, conventions, and implementation patterns.
- Search for specific classes and methods rather than scanning entire repositories.
- Do not unnecessarily reproduce or copy entire reference files.
- Prefer established patterns from the reference projects when applicable.

## 3. Coding Guidelines

- Maintain compatibility with Minecraft 1.7.10.
- Follow the project's existing architecture and naming conventions.
- Prefer clean, modular, maintainable Java code.
- Avoid unnecessary complexity.
- Avoid introducing modern Minecraft or Forge APIs.
- Check existing implementations before creating new systems.
- Reuse existing functionality whenever possible.
- Avoid unnecessary dependencies.

## 4. Modification Guidelines

- Make targeted changes rather than rewriting entire classes.
- Only modify files necessary for the requested task.
- Preserve existing functionality unless explicitly instructed otherwise.
- Do not modify unrelated code.
- Before making substantial architectural changes, explain the proposed approach.
- Do not remove existing functionality without explaining why.
- Do not overwrite user changes without permission.

## 5. Development Workflow

Before implementing a feature:
1. Understand the requested functionality.
2. Inspect relevant existing classes.
3. Identify dependencies and related systems.
4. Explain the implementation approach when the task is substantial.

When implementing:
1. Make the necessary changes.
2. Check for compatibility with existing systems.
3. Build the project when appropriate.
4. Report any errors or unresolved issues.

## 6. Git Guidelines

- Do not commit, push, merge, or delete branches without explicit permission.
- Preserve existing user changes.
- Review modifications before completing a task.
- Identify all created, modified, and deleted files.

## 7. Communication

- Explain important implementation decisions.
- Keep routine responses concise.
- Point out potential problems and compatibility concerns.
- Do not assume unfamiliar project functionality.
- Ask questions when requirements are ambiguous.

## 8. Context and Token Efficiency

- Avoid repeatedly reading files that have not changed.
- Search for specific classes and methods instead of scanning entire directories.
- Avoid unnecessarily large terminal outputs.
- Do not reread reference repositories without a specific reason.
- Keep project documentation updated when significant architectural decisions or features are implemented.
- Prefer concise summaries of completed work.

## 9. Important Restrictions

- Do not upgrade Minecraft, Forge, Gradle, or Java versions without explicit permission.
- Do not replace existing systems with modern equivalents.
- Do not make broad refactoring changes unless requested.
- Do not assume that modern Forge documentation applies to Minecraft 1.7.10.