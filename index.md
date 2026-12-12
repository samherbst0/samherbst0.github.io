---
layout: page
title: Home
permalink: /
---

**Professional Self-Assessment**

I am Sam Herbst, a quality assurance engineer completing my Bachelor of Science in Computer Science at Southern New Hampshire University. My professional focus is software quality and the processes that produce it: finding out how software fails, proving whether it has been fixed, and helping teams make good release decisions from that evidence. I am moving from quality assurance into engineering program management and process improvement, where that same discipline is applied across many teams at once. This ePortfolio is the evidence behind the claims in this introduction. It contains three of my own course projects, a recorded review of their weaknesses, and an enhancement of each one that is backed by tests, benchmarks, or measured query plans.

## What the program taught me about myself

When I started the Computer Science program, I already knew how to test software. What I gained was the ability to build it, design it, and secure it myself, which changed how I test and how I talk with the engineers I support. Writing my own C++, Java, and Python across the program showed me why defects appear where they do. Courses in the software development lifecycle and systems analysis showed me that many defects begin long before any code is written, in unclear requirements and unmanaged trade-offs. That is the main reason I am moving toward program management: the biggest improvements in quality come from how work is planned, scoped, and verified, not only from catching bugs at the end.

The program also clarified my values. I believe a claim about software is only as strong as the evidence behind it, so I measure before I assert. I believe in candor about limits: when a protection depends on configuration I could not enforce, my documentation says so instead of overstating it. I also believe quality is a team responsibility, and that the most useful thing a quality professional can do is make it easy for everyone else to know where a project stands.

Building this ePortfolio made those strengths concrete. Across the capstone I wrote **271 automated tests**, made course lookups in a C++ planner **about 350 times faster**, cut a database query from examining **9,999 documents to the 17** it returns, and replaced plain-text passwords with salted hashing. More importantly, I ran the full cycle a program manager is responsible for: a review that set the scope, a plan for each deliverable, a milestone for each delivery, and verified results at the finish. That combination of hands-on engineering and delivery discipline is what I offer an employer.

## Collaborating in a team environment

In CS-250, Software Development Life Cycle, I worked through a Scrum project for a travel company, SNHU Travel, and rotated through the roles on the team. I wrote the team charter, setting the sprint ceremonies, communication rules, and how defects would be triaged at the Daily Scrum. As product owner I wrote user stories from the client meeting. Then, as tester, I wrote test cases against those same stories and saw how much a tester depends on precise requirements. When a story was unclear, I sent the product owner specific questions about test data and expected behavior instead of guessing. Partway through the sprint the client changed the project's focus to wellness trips. The team reshuffled stories, development work, and test cases and still delivered on time, which showed me why agile teams plan for change instead of resisting it. My professional work in quality assurance follows the same pattern: I work alongside developers to reproduce, prioritize, and verify defects, and a clear bug report or test plan is often what lets a team agree on what to do next.

I build the same collaboration into my code. I write documentation for the reader who will maintain the code after me, keep original and changed versions side by side so reviewers can compare them, and design code with interfaces and fast tests so a teammate can change it safely. These habits create an environment in which people with different roles can make informed decisions together.

## Communicating with stakeholders

Much of my work is translating technical detail into decisions. In CS-255, System Analysis and Design, I turned a client interview with DriverPass, a driver-training company, into a business requirements document that gave every module a measurable completion criterion, such as "can a user book an in-person lesson through the app?" I then designed the system in UML use case, activity, sequence, and class diagrams, built a Gantt chart, and presented the design to the client. In CS-319, UI/UX Design and Development, I interviewed users, built personas, and tested a paper prototype for a grocery-scanning app. When users said speed mattered more than social features, I dropped the login and sharing features and replaced them with simple local bookmarks. For a second client, the lender Kiva, I designed a text-only, number-driven interface so borrowers with basic feature phones and limited data plans could still apply for loans.

I have also written for nontechnical readers with real stakes. In CS-370, Current and Emerging Trends in Computer Science, I wrote a white paper to a European Union regulator explaining how a company's neural networks personalize content and which GDPR principles that put at risk, with recommendations that kept the business model intact. In this capstone, I communicated the same work to three audiences: a recorded code review for technical peers and managers, written narratives for readers who want to know what changed and why, and before-and-after tables for anyone who needs the result at a glance. My instructor described the code review as thorough, organized, and technically detailed.

## Data structures and algorithms

My strength in algorithms is choosing a structure on its trade-offs and then proving the choice with measurement. In CS-300, Data Structures and Algorithms, I wrote pseudocode and a runtime analysis comparing a vector, a hash table, and a binary search tree for an advising program. In CS-210, Programming Languages, I built a C++ item tracker that used a map to count item frequencies and print them as a histogram. In CS-370, I trained a pirate agent to find treasure in a maze with deep Q-learning, using a replay memory and a neural network that estimates the value of each move. That project showed me how differently a learning algorithm solves a problem compared with a person, who would reason about the maze and backtrack.

I have learned that Big-O analysis tells you how an algorithm grows, but only measurement tells you what it costs. In my capstone, a benchmark showed that one step I had assumed was free dominated a scheduling algorithm's run time. Replacing it with a union-find structure cut that time by roughly 80 percent. Checking assumptions with data is a habit I bring to any performance question.

## Software engineering and databases

Across the program I built software in several languages and on several platforms. In CS-320, Software Testing, Automation, and Quality Assurance, I wrote contact, task, and appointment services in Java and wrote a JUnit test for each requirement as I wrote the code, which is where my professional experience and coursework meet most directly. In CS-330, Computational Graphics and Visualization, I modeled a cartoon living room in C++ and OpenGL with textured objects, material lighting from several sources, and keyboard and mouse camera controls. In CS-350, Emerging Systems Architectures and Technologies, I built a smart thermostat prototype on a Raspberry Pi in Python as a three-state machine. It read a temperature sensor over I2C, drove LEDs and buttons through GPIO, and reported status over UART, and I compared three hardware architectures for the production version. In CS-465, Full Stack Development, I designed and built Travlr Getaways, a three-tier MEAN-stack application with a REST API and an Angular admin app protected by JSON Web Tokens.

On the database side, DAD-220, Introduction to Structured Database Environments, had me build a MySQL schema from an entity relationship diagram, with foreign keys linking customers, orders, and returns. I also queried fleet maintenance data to find the most frequent repairs and the region with the most failures, then recommended how the maintenance team could adjust staffing and parts stock. CS-340 and CS-465 taught me document databases with MongoDB. I rely on well-founded practices such as layered architectures, design documents, automated tests, and measured performance, because they deliver software that keeps working as it changes.

## Security

I treat security as part of quality: a feature that can be abused is a defect. In CYB-200, Cybersecurity Foundations, I analyzed incidents such as malware delivered through phishing and an insider who copied confidential files to a personal device, and recommended controls such as security awareness training and phishing simulations. In CS-305, Software Security, I wrote a vulnerability assessment for Artemis Financial, a financial planning company, using the OWASP Dependency-Check tool to find known vulnerabilities in its libraries. I then refactored its application to use HTTPS with a generated certificate, recommended AES-256 encryption, added checksum verification, and ran the dependency check again to confirm the fixes introduced no new vulnerabilities.

In CS-405, Secure Coding, I wrote a secure development policy for a software company, Green Pace. It defined ten C++ coding standards based on the SEI CERT standard, ranked each one by severity and likelihood, and mapped each to automated checks in Clang-Tidy, SonarQube, or Cppcheck that run in a CI/CD pipeline. It also set encryption rules for data at rest, in flight, and in use. In CS-410, Software Reverse Engineering, I reverse engineered a compiled program from assembly back to C++ and documented nine vulnerabilities, including a hard-coded password, a buffer overflow, and unlimited login attempts. Reviewing my own older code with the same mindset in this capstone turned up problems I had not planned to look for, such as a delete operation that ignored which user owned a record.

## How the artifacts fit together

The three artifacts in this portfolio were chosen to show range and one consistent way of working. They cover three languages (Java, C++, and Python), three platforms (mobile, console, and web), and both relational and document databases. Each follows the same loop: review the original honestly, plan the enhancement, build it, and prove it with evidence. Together they show the full set of skills described above, and the work is organized in the order it was done:

- **[Code Review]({{ "/code-review/" | relative_url }})**: a recorded walkthrough of all three artifacts in their original state, with the weaknesses I found and the enhancements I planned.
- **[Enhancement One: Software Design and Engineering]({{ "/enhancement-one/" | relative_url }})**: my CS-360 Weight Tracker Android app, rebuilt with the Model-View-ViewModel architecture, salted PBKDF2 password hashing, input validation, a data-preserving database migration, and 57 automated tests.
- **[Enhancement Two: Algorithms and Data Structures]({{ "/enhancement-two/" | relative_url }})**: my CS-300 ABCU Course Planner in C++, rebuilt around a self-written AVL tree and a prerequisite graph with topological sorting and cycle detection, with 37 unit tests and benchmarks against the standard library.
- **[Enhancement Three: Databases]({{ "/enhancement-three/" | relative_url }})**: my CS-340 Grazioso Salvare Animal Shelter Dashboard in Python and MongoDB, with least-privilege roles, a measured compound index, schema validation, injection protection, aggregation pipelines, and 177 tests.

Each enhancement page includes its narrative, the course outcomes it meets, and links to both the original and enhanced code.

| Category | Artifact | Original course | Language and tools |
|---|---|---|---|
| Software Design and Engineering | Weight Tracker Android app | CS-360: Mobile Architecture and Programming | Java, SQLite, Android |
| Algorithms and Data Structures | ABCU Course Planner | CS-300: Data Structures and Algorithms | C++ |
| Databases | Grazioso Salvare Animal Shelter Dashboard | CS-340: Client/Server Development | Python, MongoDB, Dash |

## Program outcomes

The Computer Science program defines five outcomes. The table below shows where this ePortfolio gives evidence for each one.

| Outcome | Where it is shown |
|---|---|
| **1. Collaborative environments:** employ strategies for building collaborative environments that enable diverse audiences to support organizational decision-making | Original and enhanced code kept side by side for review; a README for each project that explains every change and how to run its tests; interfaces and fast tests in the Weight Tracker so a teammate can change it safely; my CS-250 Scrum team experience above |
| **2. Professional communication:** design, develop, and deliver professional-quality oral, written, and visual communications adapted to specific audiences | The recorded [code review]({{ "/code-review/" | relative_url }}) for technical peers; a written narrative for each enhancement; before-and-after tables, the benchmark write-up, and the query-plan report for readers who want results at a glance |
| **3. Algorithmic solutions and trade-offs:** design and evaluate computing solutions using algorithmic principles while managing design trade-offs | The AVL tree, topological sort, cycle detection, and union-find term planner in [Enhancement Two]({{ "/enhancement-two/" | relative_url }}), each analyzed with Big-O notation and measured against std::map and a hash table; the compound index in [Enhancement Three]({{ "/enhancement-three/" | relative_url }}), weighed against its storage and write cost |
| **4. Well-founded techniques and tools:** use well-founded and innovative techniques, skills, and tools to deliver value | The MVVM architecture and database migration in [Enhancement One]({{ "/enhancement-one/" | relative_url }}); CMake, Google Test, and sanitizer builds in Enhancement Two; aggregation pipelines, schema validation, explain plans, and pytest in Enhancement Three; 271 automated tests in all |
| **5. Security mindset:** anticipate adversarial exploits, mitigate design flaws, and protect data and resources | Salted PBKDF2 password hashing, constant-time comparison, and an ownership check on deletes in Enhancement One; untrusted-input hardening in Enhancement Two; secrets moved to environment variables, least-privilege database roles, NoSQL injection protection, and refusal of mass deletes in Enhancement Three |

## Code

The original version of each artifact is in the [`reference/` folder](https://github.com/samherbst0/samherbst0.github.io/tree/main/reference), and the enhanced version is in the [`enhanced/` folder](https://github.com/samherbst0/samherbst0.github.io/tree/main/enhanced), so reviewers can compare them. Each enhanced project has its own README explaining the changes and how to run its tests. The database credentials in the original CS-340 files are masked, and the enhanced version reads them from environment variables.
