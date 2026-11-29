# Declare each Tool once and validate its arguments before execution

Option names, argument rules, execution wiring, and usage text can drift when maintained separately. Keep one declaration per Tool, bind it to a typed Tool Request and its execution, and derive both CLI help and the README usage block from those declarations. Help Requests belong to the Cli; `-h` and `--help-markdown` provide the plain-text and Markdown views.

We chose strict inputs over retaining silent acceptance: the Cli rejects extra arguments, password lengths outside `8–1024` are rejected instead of clamped, and media output names must match their format (`.pdf` for PDF, `.jpg` or `.jpeg` for JPEG, case-insensitive). Scripts that relied on the old behavior must adjust their arguments. Invalid input remains a usage error (`2`) under [ADR-0001](0001-cli-exit-codes.md); filesystem-dependent checks remain in the execution path.
