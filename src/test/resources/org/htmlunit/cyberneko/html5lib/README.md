# HTML parser tests (html5lib)

The `.dat` files are the tree construction tests of the browsers. They are maintained by the web-platform-tests project
([html/syntax/parsing/resources](https://github.com/web-platform-tests/wpt/tree/master/html/syntax/parsing/resources), the format is
described there), before June 2026 they were part of html5lib-tests. See `LICENSE.md` for the license of the files.

Version: 2aa891eb3024f058cba64dd21b947b49320ecafd (2026-12-31)

Differences to the original files:

- the control characters U+0000, U+000C, and U+000D are written as `\x00`, `\x0C`, and `\x0D`, so all files are text files
- the files `scripted_*.dat` are missing, these tests need JavaScript

`Html5LibTest` runs the tests. `known-failures.txt` is the list of the tests with a different result. Many of them are not
possible for a SAX parser, because the events already sent can't be changed (e.g. content that is moved in front of a table). The
test fails also if a test of this list works; remove it from the list then. Every run writes the current list to
`target/html5lib-known-failures.txt`.
