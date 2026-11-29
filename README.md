# MyLittleTools

A collection of useful small tools written in Java for various everyday tasks including file hashing, image conversion, PDF manipulation, and password generation.

## Features

- File hash comparison (SHA-256)
- WEBP to JPG image conversion
- JPG images to PDF converter
- PDF merging utility
- Multiple JPG images merging into one
- Random password generator with history tracking
- SQLite database viewer for password history

## Tech Stack

- Java 21
- Maven
- Apache PDFBox 3.0.0
- SQLite JDBC 3.47.0.0
- TwelveMonkeys ImageIO WEBP plugin 3.9.4

## Building the Project

To build the project, you need to have Java 21 and Maven installed on your system.

```bash
mvn clean package
```

This will generate a fat JAR file in the `target` directory named `MyLittleTools-jar-with-dependencies.jar`.

## Usage

<!-- usage:start (generated; do not edit by hand, run: mvn -q test-compile exec:java@update-readme) -->
```
java -jar MyLittleTools option [argument1] [argument2] ...
```

Options and Arguments:

- `-hash <file1> <file2>`: Compare two files by hash.
- `-w <imageFolderPath>`: Convert WEBP images into JPG format.
  - `imageFolderPath`: directory of .webp files
- `-p <imageDirectory> <finalSaveName.pdf>`: Combine multiple JPG images into a single PDF file.
  - `imageDirectory`: directory of .jpg files
  - `finalSaveName.pdf`: output file ending in .pdf
- `-m <pdfDirectory> <finalSaveName.pdf>`: Merge a list of PDF files into a single PDF.
  - `pdfDirectory`: directory of .pdf files
  - `finalSaveName.pdf`: output file ending in .pdf
- `-mi <jpgDirectory> <finalSaveName.jpg>`: merge multiple images into single jpg format image (jpg format only)
  - `jpgDirectory`: directory of .jpg files
  - `finalSaveName.jpg`: output file ending in .jpg or .jpeg
- `-randpass <length>`: Generate a password with a specific length.
  - `length`: integer from 8 to 1024 (inclusive)
- `-viewsql <databasePath>`: View all stored passwords in the database.
- `-h`: Print this help message.
- `--help-markdown`: Print this help message as Markdown.
<!-- usage:end -->

## Exit Codes

- `0` — success, including a help request (`-h`, `--help-markdown`, or no arguments at all)
- `1` — internal failure, such as an unreadable file
- `2` — usage error: an unknown option, the wrong number of arguments, an invalid argument value, a directory with no matching files, or a blank output name

Recorded in `docs/adr/0001-cli-exit-codes.md`.

## Notes

- For image merging operations, files are processed in alphabetical order
- The random password generator creates passwords with alphanumeric characters and special symbols (!#$@)
- Generated passwords are automatically stored in a SQLite database named `database.sql` in the current directory to prevent duplicates
- All operations provide progress feedback in the console