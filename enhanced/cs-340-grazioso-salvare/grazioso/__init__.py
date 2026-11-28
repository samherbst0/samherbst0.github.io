"""Grazioso Salvare animal shelter data layer (CS-499 enhanced version).

Modules
-------
config      Reads connection settings from environment variables.
validation  Field whitelist, document validation, and query/update guards.
crud        AnimalShelter: create, read, update, delete, and aggregate.
queries     Rescue-type filters and the index that serves them.
pipelines   Aggregation pipelines used by the dashboard.
importer    Loads the Austin Animal Center CSV with type checks.
admin       Builds the schema validator, indexes, roles, and users.
"""

__version__ = "2.0.0"
