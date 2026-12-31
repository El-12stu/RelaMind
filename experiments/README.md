# Framework validation projects

These small Maven projects are isolated compatibility checks. They are not part of the production application and their results do not prove production database, provider, security, or load behavior.

- [`session-jdbc`](session-jdbc/README.md): Spring AI Session JDBC persistence and DashScope bean wiring on the versions used by the main project.
- [`graph-checkpoint`](graph-checkpoint/README.md): basic Spring AI Alibaba Graph checkpoint recovery with file-backed H2.

Run a check from the repository root with the command documented in its project README.
