# Parser probe documents

The local independent parser check uses these small documents to verify text
extraction for the affected format. Each contains the synthetic sentinel
`ioc parser check`. The Word binary uses the
[Apache POI REL_5_5_1 empty Word fixture](https://github.com/apache/poi/blob/REL_5_5_1/test-data/document/empty.doc),
distributed under Apache License, Version 2.0. The sentinel was inserted and
the author fields were removed. The remaining fixtures were generated with
Apache POI and PDFBox.
