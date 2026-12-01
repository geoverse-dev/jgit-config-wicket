# Privacy

`jgit-config-wicket` renders Git-backed configuration operations in Apache Wicket. It uses the repository supplied by its host and may place operation results, repository status, changed paths, history, commit messages, author metadata, and user-entered values in server-side Wicket page or session state.

The library does not include telemetry, analytics, advertising, or automatic reporting to the maintainers. It does not independently contact external services. Network Git operations occur only when enabled by the host and requested through the underlying `jgit-config` library.

Configuration files, Git history, commit metadata, Wicket session state, and configured remote repositories may contain personal data or sensitive information. Removing a file from the current tree does not remove earlier copies from Git history.

Operators and embedding applications are responsible for authentication, authorization, session protection, retention, deletion, remote configuration, and operation under applicable data-protection laws, including the GDPR where applicable. This project does not represent that a deployment is compliant with any regulation.
