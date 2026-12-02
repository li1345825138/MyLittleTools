# MyLittleTools

A collection of small command-line tools. Each tool does one independent thing, and the command line is the only way in.

## Language

**Tool**:
One independent thing the program can do — merge PDFs, convert WEBP to JPG, generate a password. Every Tool is reachable through exactly one Option.
_Avoid_: command, operation, feature

**Option**:
A named way to select a Tool in the Cli (e.g. `-mi`), with an ordered list of required arguments.
_Avoid_: flag, switch, command

**Cli**:
One command-line invocation and its outcome: a Help Request, a Tool run, or a failure.
_Avoid_: application, runner, command handler

**Help Request**:
A request for Cli usage information without selecting a Tool.

**Tool Request**:
A selected Tool with the values for its required arguments.

**Tool Result**:
The facts a Tool returns after a successful run, such as the files it created or the outcome of a comparison.

**Tool Progress**:
A fact reported while a Tool is running, such as the start of writing an output file. Progress can be reported even when the run later fails.

**Input Directory**:
The location a media Tool reads files of its declared kind from. It is usable only if it is a directory with at least one matching file immediately inside it.

**Password History**:
The passwords previously generated and recorded together in one store. A password is new to a history if it is not currently recorded there, regardless of what other histories contain.
