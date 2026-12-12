---
layout: page
title: Databases
permalink: /enhancement-three/
---

**Enhancement Three: Databases**

- **Artifact:** Grazioso Salvare Animal Shelter Dashboard, CS-340
- **Tools:** Python, MongoDB, PyMongo, Dash, pytest
- **Enhanced code:** [enhanced/cs-340-grazioso-salvare](https://github.com/samherbst0/samherbst0.github.io/tree/main/enhanced/cs-340-grazioso-salvare)
- **Original code:** [reference/cs-340-grazioso-salvare](https://github.com/samherbst0/samherbst0.github.io/tree/main/reference/cs-340-grazioso-salvare)
- **Submitted:** Milestone Four, November 2026

The narrative below explains why I chose this artifact, how I enhanced it, which course outcomes it shows, and what I learned.

## Artifact Description

The artifact for this enhancement is the Grazioso Salvare Animal Shelter Dashboard, which I built for CS-340, Client/Server Development, as Project Two in October 2025. Grazioso Salvare trains dogs for search and rescue, and the dashboard helps its staff find suitable dogs in Austin Animal Center outcome data. It has two parts: a Python module, CRUD_Python_Module.py, that wraps create, read, update, and delete operations on a MongoDB collection through PyMongo, and a Jupyter notebook that runs a Dash web app with rescue-type filters, a data table, a breed pie chart, and a location map. For CS-499, I rebuilt the database layer around security, data integrity, and query performance, and I rebuilt the dashboard on top of it as a normal Python program. The enhanced version is 2.0, and the original files are included in a reference folder, with the database password masked, so the two versions can be compared.

## Justification for Inclusion

I selected this artifact because it is the only project in my portfolio that talks to a real database server, so it is the best place to show database skills beyond a single file. It also had clear weaknesses that I found in my Milestone One code review. The database user name and password were written into both files. The dashboard connected with an account that could write to and delete from the whole database, even though it only reads. Calling delete with an empty filter would erase every record, and any filter was passed to MongoDB unchecked. No index supported the rescue queries, so finding 17 water-rescue dogs meant reading all 10,000 documents. The dashboard also loaded the entire collection into the browser when it started. The code worked in a class demo, but none of these problems would be acceptable in production.

The first component that shows my skills is credential handling and least privilege. Connection settings now come from environment variables in a .env file that Git ignores, following the OWASP guidance to keep secrets out of source code (OWASP Cheat Sheet Series, n.d.). User names and passwords are URL-escaped, the settings object never prints the password, and a test fails if a connection string with a password ever appears in the code. A setup script creates two custom MongoDB roles that are limited to the animals collection (MongoDB, n.d.-a). The dashboard's account can only run find, and a separate editor account adds insert, update, and remove. Neither role can drop the collection, change indexes, or manage users; those tasks use an administrator account that only the setup scripts read.

The second component is indexing, backed by measured evidence. All three rescue filters match one value of sex_upon_outcome, a short list of breeds, and a range of ages, so I created one compound index on those three fields. MongoDB's ESR guideline says that equality fields should come before range fields, and that an \$in list with fewer than 200 values behaves like an equality match (MongoDB, n.d.-b). The age range is therefore the last field. A script runs MongoDB's explain command on each rescue query before and after the index is created. On my Mac (MongoDB 9.0.8, 9,999 documents), the water-rescue query changed from a full collection scan that examined 9,999 documents to an index scan that examined 21 index keys and 17 documents to return the same 17 dogs. Every indexed query read only the documents it returned. Execution time fell from about 4 milliseconds to under 1, which the report rounds to 0. At this data size time is small either way, so the number of documents examined is the better measure, because it grows with the collection. The full results are below:

| Rescue type | Index | Plan | Keys examined | Docs examined | Returned | Time (ms) |
|------------------------------|-----------------------|----------|-------------------|-------------------|--------------|---------------|
| Water Rescue                 | Default \_id only     | COLLSCAN | 0                 | 9,999             | 17           | 4             |
| Water Rescue                 | Compound rescue index | IXSCAN   | 21                | 17                | 17           | 0             |
| Mountain/Wilderness Rescue   | Default \_id only     | COLLSCAN | 0                 | 9,999             | 5            | 4             |
| Mountain/Wilderness Rescue   | Compound rescue index | IXSCAN   | 12                | 5                 | 5            | 0             |
| Disaster/Individual Tracking | Default \_id only     | COLLSCAN | 0                 | 9,999             | 4            | 4             |
| Disaster/Individual Tracking | Compound rescue index | IXSCAN   | 10                | 4                 | 4            | 0             |

The third component is data integrity. One table in the code lists every allowed field with its type, range, and whether it is required. The same table builds the MongoDB \$jsonSchema validator, which rejects bad inserts and updates from any client, so the database and the Python checks cannot drift apart (MongoDB, n.d.-c). A typed importer replaces mongoimport, which had stored the first CSV column under the field name "1" and guessed every value's type. The importer reports each bad row by line number and loads nothing unless told to skip bad rows. A unique index on the animal ID and outcome date stops the same record from being loaded twice.

The fourth component is safe query handling. Filters may only use known field names and a short list of comparison and logical operators, which blocks NoSQL injection through operators such as \$where, which runs JavaScript on the server (OWASP Foundation, n.d.). Values that come from users must be plain values, so a value such as {"\$ne": null} cannot change a query's meaning. Delete and update refuse an empty filter. Aggregation pipelines may only use read-only stages, so \$out, \$merge, and \$lookup are rejected. The dashboard's column filters are typed by users in the browser, so they are translated into a filter that allows only on-screen columns, converts numbers, and escapes every special character in "contains" text so it cannot act as a regular expression.

The fifth component moves work from the browser to the database. The breed chart and a new outcome summary now come from aggregation pipelines that use \$match, \$group, \$sort, and \$limit, so MongoDB returns ten summary rows instead of every document. The table asks for one page of ten rows at a time with skip and limit, sorts on the server, and uses a projection that returns only the columns on screen without \_id. The final component is evidence: 177 pytest tests run against mongomock, an in-memory stand-in for MongoDB, so they need no server. The following table summarizes the changes:

| Area | Original (CS-340) | Enhanced (CS-499) |
|------------------|----------------------------------------|---------------------------------------------------------------------------|
| Credentials      | Hard-coded in two files                | Environment variables; .env ignored by Git                                |
| Database account | readWrite on the whole aac database    | Dashboard: find on aac.animals only; editor: find, insert, update, remove |
| Rescue queries   | Full scan of all 9,999 documents       | Compound index; 17 documents examined for water rescue                    |
| Schema           | None                                   | \$jsonSchema validator (strict, error) and matching Python checks         |
| Duplicates       | Nothing prevented them                 | Unique index on animal_id and datetime                                    |
| delete({})       | Erased every document                  | Refused, as is update({}, ...)                                            |
| Injection        | Any filter passed through              | Field and operator whitelist; plain values for user input                 |
| Breed chart      | Counted in the browser with pandas     | Aggregation pipeline                                                      |
| Table            | All 10,000 records sent to the browser | Server-side paging, sorting, and filtering                                |
| Server down      | Unhandled error after a 30-second wait | Message on screen after 5 seconds                                         |
| Tests            | None                                   | 177 pytest tests                                                          |

## Course Outcomes

In Module One, I planned for this enhancement to show progress toward three outcomes. The main one was Outcome 5, developing a security mindset. I met it by removing the credentials from the code, replacing an over-privileged account with two narrow roles, blocking operator injection, and refusing deletes and updates that would match every record. I treated every input as untrusted, including the CSV file, the table's sort and filter settings, which come from the browser, and pipelines built in code. To show that these checks really work, I deliberately broke six of them one at a time and confirmed that the tests failed.

I also met Outcome 3, designing solutions while managing trade-offs, and Outcome 4, using well-founded tools and techniques. An index speeds up reads but uses storage and slows every write, because MongoDB must update the index too. For a dashboard that reads far more often than it writes, that trade is worth making. Paging with skip has a similar trade-off: it is simple, but MongoDB still steps over every skipped record, so a very deep page costs more than the first one. With 1,000 pages of shelter data that cost is small, and range-based paging would be the next step for a much larger collection. For Outcome 4, I used compound indexes, explain plans, schema validation, aggregation pipelines, role-based access control, and pytest, which are all standard industry practice. The README and the generated query-plan report also support Outcome 2, because they explain each decision to a reader who has not seen the code.

I have four updates to my outcome-coverage plan. First, my Module One plan listed the index fields with breed first. I put sex_upon_outcome first instead, because MongoDB treats a short \$in list like an equality match, so either order is valid, and an index that starts with sex can also serve a filter on sex alone. The age range stays last either way. Second, I planned to let delete remove everything when the caller confirms it. Instead, the application never deletes everything; that is an administrator task in the setup script, which asks for the collection name before it drops anything. Third, I added the unique outcome index and the typed importer, which were not in the plan, because of what I found in the data. Fourth, in my Module Five journal I asked whether schema validation or a least-privilege user would add enough depth. I chose to do both. Before publishing the final ePortfolio, I also checked every commit in this repository's Git history and confirmed that the old password never appears; the original files were committed with it already masked.

## Reflection

The most important thing I learned is to find out what a document represents before designing indexes around it. My first version put a unique index on animal_id, because I assumed each document was one animal. The first test run proved me wrong. 138 animals appear more than once, 140 extra rows in all, because each document is an outcome, and an animal can come back to the shelter and leave again. The unique key is the animal ID together with the outcome date. If I had added that index to a production database, it would have rejected real records.

Validation found a second problem in data I had used since CS-340. One record has an outcome dated seven weeks before the animal's date of birth, which gives it an age of minus seven weeks. The original program loaded it without complaint. I chose to reject it and report its line number instead of quietly correcting it, because a program should not guess what the right value was. It matches no rescue filter, so the dashboard's results did not change. As a quality assurance engineer, I found this a familiar lesson: validation is only useful if you trust it enough to let it reject data you assumed was good.

The hardest challenge was testing a database layer without a database server. Mongomock made fast tests possible, but it has limits. It cannot produce a query plan, and it does not enforce roles. I therefore unit-tested the role and user commands as data, checking for example that the dashboard role contains only find and inherits nothing, and I measured the query plans on a real MongoDB server on my Mac. Doing that taught me the difference between creating a role and enforcing it. A default Homebrew MongoDB runs with authentication turned off, so the roles exist but the server does not check them until authorization is enabled. I documented that step in the README rather than claim protection the server was not providing. Mongomock also checks unique indexes slowly, so my first test run took more than five minutes. Loading the test data before building the indexes brought the full suite down to about 35 seconds.

The deliberate break tests taught me something too. When I removed the operator check, the \$where test still passed, which at first looked like a gap in the tests. It turned out that two other checks, one on field names and the field whitelist, each block \$where on their own. That is defense in depth working as intended, and it changed how I read a passing test. Finally, after adding server-side paging, I realized that I had removed the table's column filters, which the original project specification required. Rather than leave that regression in, I rebuilt the filters on the server with the same validation as the rest of the code, and the breed chart and summary now follow them. Each of these decisions came from the same question I asked in my other enhancements: how would I prove that this works?

## References

MongoDB. (n.d.-a). *createRole (database command)*. MongoDB Manual. https://www.mongodb.com/docs/manual/reference/command/createRole/

MongoDB. (n.d.-b). *The ESR (Equality, Sort, Range) guideline*. MongoDB Manual. https://www.mongodb.com/docs/manual/tutorial/equality-sort-range-guideline/

MongoDB. (n.d.-c). *Specify validation level for existing documents*. MongoDB Manual. https://www.mongodb.com/docs/manual/core/schema-validation/specify-validation-level/

OWASP Cheat Sheet Series. (n.d.). *Secrets management cheat sheet*. OWASP Foundation. https://cheatsheetseries.owasp.org/cheatsheets/Secrets_Management_Cheat_Sheet.html

OWASP Foundation. (n.d.). *Testing for NoSQL injection*. In *Web security testing guide*. https://owasp.org/www-project-web-security-testing-guide/latest/4-Web_Application_Security_Testing/07-Input_Validation_Testing/05.6-Testing_for_NoSQL_Injection
