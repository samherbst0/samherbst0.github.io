"""Grazioso Salvare Animal Shelter Dashboard (CS-499 enhanced version).

Run from the project folder:

    python dashboard/app.py          # then open http://127.0.0.1:8050

Changes from reference/ProjectTwoDashboard.ipynb
-----------------------------------------------
* Connects as the read-only ``aacdashboard`` user from environment variables;
  no password in the code.
* Rescue filters come from grazioso.queries, the same definitions the tests
  and the query-plan script use.
* The table asks MongoDB for one page of 10 rows at a time (skip + limit)
  and sorts and filters on the server, instead of loading every animal into
  the browser. Column filters typed in the table are translated into a
  validated MongoDB filter (see table_filter), so the chart and summary
  follow them too.
* The breed chart is computed by a MongoDB aggregation pipeline instead of
  counting rows in the browser.
* A summary line shows how many animals match and their outcomes, also from
  an aggregation pipeline.
* ``_id`` is excluded by the query projection, so no column has to be dropped.
* Plain Dash instead of JupyterDash, which is no longer maintained.
* If the database is unreachable, the page shows a message instead of a
  stack trace, and debug mode is off unless DASH_DEBUG=1.
"""

from __future__ import annotations

import base64
import logging
import os
import re
import sys
from pathlib import Path
from typing import Any, Dict, List, Optional

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT))

import dash_leaflet as dl  # noqa: E402
import pandas as pd  # noqa: E402
import plotly.express as px  # noqa: E402
from dash import Dash, Input, Output, ctx, dash_table, dcc, html  # noqa: E402

from grazioso.crud import AnimalShelter, ShelterDatabaseError  # noqa: E402
from grazioso.pipelines import breed_distribution, outcome_summary  # noqa: E402
from grazioso.queries import RESCUE_TYPES, RESET, rescue_query  # noqa: E402
from grazioso.validation import ValidationError, contains_pattern  # noqa: E402

log = logging.getLogger(__name__)

COLUMNS = ["animal_id", "name", "animal_type", "breed", "color", "sex_upon_outcome",
           "age_upon_outcome", "age_upon_outcome_in_weeks", "outcome_type",
           "outcome_subtype", "date_of_birth", "datetime", "location_lat", "location_long"]
PROJECTION = {"_id": 0, **{c: 1 for c in COLUMNS}}
NUMERIC_COLUMNS = {"age_upon_outcome_in_weeks", "location_lat", "location_long"}
PAGE_SIZE = 10
# animal_id + datetime is unique, so this order is stable from page to page,
# and the default sort can use the animal_outcome_unique index.
DEFAULT_SORT = [("animal_id", 1), ("datetime", 1)]
AUSTIN = (30.75, -97.48)
LOGO = Path(__file__).with_name("Grazioso Salvare Logo.png")


def _logo_src() -> Optional[str]:
    if not LOGO.exists():
        return None
    return "data:image/png;base64," + base64.b64encode(LOGO.read_bytes()).decode()


# One clause of the DataTable filter syntax, for example
#   {breed} contains Lab      {age_upon_outcome_in_weeks} >= 52
# Clauses are joined with "&&". "s" prefixes (case-sensitive) are accepted
# and treated like the plain operator.
_CLAUSE = re.compile(r"^\{(?P<col>[^{}]+)\}\s*(?P<op>s?(?:contains|>=|<=|!=|=|>|<|eq|ne|ge|le|gt|lt))\s+(?P<val>.+)$")
_OPS = {"=": "$eq", "eq": "$eq", "!=": "$ne", "ne": "$ne", ">": "$gt", "gt": "$gt",
        ">=": "$gte", "ge": "$gte", "<": "$lt", "lt": "$lt", "<=": "$lte", "le": "$lte"}


def table_filter(filter_query: Optional[str]) -> Dict[str, Any]:
    """Translate the table's filter_query into a MongoDB filter.

    filter_query is typed by the user in the browser, so nothing in it is
    passed through: the column must be one shown on screen, the operator
    must be in _OPS or "contains", numbers are converted, and "contains"
    text is escaped by contains_pattern. Anything else raises ValueError.
    """
    if not filter_query or not filter_query.strip():
        return {}
    conditions: Dict[str, Any] = {}
    for clause in filter_query.split("&&"):
        match = _CLAUSE.match(clause.strip())
        if not match or match["col"] not in COLUMNS:
            raise ValueError(f"filter not understood: {clause.strip()}")
        column, op = match["col"], match["op"].lstrip("s") or match["op"]
        text = match["val"].strip()
        if len(text) >= 2 and text[0] == text[-1] and text[0] in "\"'`":
            text = text[1:-1]
        if op == "contains":
            if column in NUMERIC_COLUMNS:
                raise ValueError(f"use =, <, or > for {column}")
            if column in conditions:
                raise ValueError(f"{column} is filtered twice")
            conditions[column] = contains_pattern(text)
            continue
        if column in NUMERIC_COLUMNS:
            try:
                value = float(text)
            except ValueError:
                raise ValueError(f"{column} needs a number") from None
        else:
            value = text
        conditions.setdefault(column, {})
        if not isinstance(conditions[column], dict):
            raise ValueError(f"{column} is filtered twice")
        conditions[column][_OPS[op]] = value
    return conditions


def combined_query(filter_type: str, filter_query: Optional[str]) -> Dict[str, Any]:
    rescue, extra = rescue_query(filter_type), table_filter(filter_query)
    if rescue and extra:
        return {"$and": [rescue, extra]}
    return rescue or extra


def sort_spec(sort_by: Optional[List[Dict[str, str]]]) -> List[tuple]:
    """Convert the table's sort_by into a MongoDB sort, ignoring any column
    that is not on screen (sort_by comes from the browser, so it is not
    trusted)."""
    spec = []
    for item in sort_by or []:
        column = item.get("column_id")
        if column in COLUMNS and item.get("direction") in ("asc", "desc"):
            spec.append((column, 1 if item["direction"] == "asc" else -1))
    used = {c for c, _ in spec}
    return spec + [s for s in DEFAULT_SORT if s[0] not in used]


def load_page(shelter: AnimalShelter, filter_type: str, page: int,
              sort_by: Optional[List[Dict[str, str]]] = None,
              filter_query: Optional[str] = None):
    rows, total = shelter.read_page(combined_query(filter_type, filter_query), page, PAGE_SIZE,
                                    sort=sort_spec(sort_by), projection=PROJECTION)
    pages = max(1, -(-total // PAGE_SIZE))
    return rows, pages, min(page, pages - 1)


def table_view(shelter: AnimalShelter, filter_type: str, page: Optional[int],
               sort_by, triggered: set, filter_query: Optional[str] = None):
    """Rows, page count, current page, and selected row for the table.

    A new rescue filter, column filter, or sort order starts again at the
    first page; only a page change keeps the requested page.
    """
    restart = {"filter-type.value", "datatable-id.sort_by", "datatable-id.filter_query"}
    if not triggered or restart & triggered:
        page = 0
    try:
        rows, pages, page = load_page(shelter, filter_type, page or 0, sort_by, filter_query)
    except (ShelterDatabaseError, ValueError):
        return [], 1, 0, []
    return rows, pages, page, [0]


def summary_text(shelter: AnimalShelter, filter_type: str,
                 filter_query: Optional[str] = None) -> str:
    try:
        query = combined_query(filter_type, filter_query)
    except ValueError as exc:  # includes ValidationError
        return f"{exc}. Example filters: Lab, > 52, = Intact Female."
    rows = shelter.aggregate(outcome_summary(query))
    total = sum(r["count"] for r in rows)
    if not total:
        return "No animals match this filter."
    parts = ", ".join(f"{r['count']} {r['outcome_type'] or 'unknown'}" for r in rows[:4])
    return f"{total:,} matching animals. Outcomes: {parts}."


def breed_figure(rows: List[Dict[str, Any]], title: str):
    if not rows:
        return None
    frame = pd.DataFrame(rows)
    return px.pie(frame, values="count", names="breed", title=title,
                  color_discrete_sequence=px.colors.sequential.RdBu)


def map_children(view: Optional[List[Dict[str, Any]]], selected: Optional[List[int]]):
    if not view:
        return [html.Div("No data available for map")]
    row = selected[0] if selected else 0
    if not 0 <= row < len(view):
        row = 0
    animal = view[row]
    lat, lon = animal.get("location_lat"), animal.get("location_long")
    if not isinstance(lat, (int, float)) or not isinstance(lon, (int, float)):
        return [html.Div("This animal has no location on file")]
    name = animal.get("name") or "Unnamed"
    breed = animal.get("breed") or "Unknown"
    return [dl.Map(style={"width": "100%", "height": "500px"}, center=list(AUSTIN), zoom=10,
                   children=[dl.TileLayer(id="base-layer-id"),
                             dl.Marker(position=[lat, lon], children=[
                                 dl.Tooltip(breed),
                                 dl.Popup([html.H4("Animal Details"),
                                           html.P(f"Name: {name}"),
                                           html.P(f"Breed: {breed}"),
                                           html.P(f"Location: ({lat:.4f}, {lon:.4f})")])])])]


def create_app(shelter: AnimalShelter) -> Dash:
    app = Dash(__name__, title="Grazioso Salvare Dashboard")
    options = [{"label": " Reset (Show All)", "value": RESET}] + [
        {"label": f" {r.label}", "value": key} for key, r in RESCUE_TYPES.items()]

    header = [html.H1("Grazioso Salvare Animal Shelter Dashboard",
                      style={"color": "#C41E3A", "fontWeight": "bold"}),
              html.H3("Sam Herbst - CS 499 Enhancement Three (Databases)",
                      style={"color": "#555", "fontStyle": "italic"})]
    logo = _logo_src()
    if logo:
        header.insert(0, html.Img(src=logo, style={"height": "100px", "margin": "20px"}))

    app.layout = html.Div([
        html.Center(header),
        html.Hr(),
        html.Div([
            html.H4("Filter Options:"),
            dcc.RadioItems(id="filter-type", options=options, value=RESET, inline=True,
                           labelStyle={"marginRight": "20px", "fontSize": "16px"}),
            html.P(id="summary-id", style={"marginTop": "10px"}),
        ], style={"margin": "20px", "padding": "15px", "backgroundColor": "#f0f0f0",
                  "borderRadius": "5px"}),
        html.Div([
            html.H4("Available Animals:"),
            dash_table.DataTable(
                id="datatable-id",
                columns=[{"name": c, "id": c,
                          "type": "numeric" if c in NUMERIC_COLUMNS else "text"}
                         for c in COLUMNS],
                data=[], sort_action="custom", sort_mode="multi", sort_by=[],
                filter_action="custom", filter_query="",
                row_selectable="single", selected_rows=[0], page_action="custom",
                page_current=0, page_size=PAGE_SIZE, page_count=1,
                style_table={"overflowX": "auto"},
                style_cell={"textAlign": "left", "padding": "10px", "fontFamily": "Arial"},
                style_header={"backgroundColor": "#C41E3A", "color": "white",
                              "fontWeight": "bold"},
                style_data_conditional=[{"if": {"row_index": "odd"},
                                         "backgroundColor": "#f9f9f9"}]),
        ], style={"margin": "20px"}),
        html.Hr(),
        html.Div(style={"display": "flex"}, children=[
            html.Div(id="graph-id", style={"width": "50%", "padding": "10px"}),
            html.Div(id="map-id", style={"width": "50%", "padding": "10px"}),
        ]),
    ])

    @app.callback(Output("datatable-id", "data"), Output("datatable-id", "page_count"),
                  Output("datatable-id", "page_current"), Output("datatable-id", "selected_rows"),
                  Input("filter-type", "value"), Input("datatable-id", "page_current"),
                  Input("datatable-id", "sort_by"), Input("datatable-id", "filter_query"))
    def update_table(filter_type: str, page: Optional[int], sort_by, filter_query):
        return table_view(shelter, filter_type, page, sort_by, set(ctx.triggered_prop_ids),
                          filter_query)

    @app.callback(Output("summary-id", "children"), Input("filter-type", "value"),
                  Input("datatable-id", "filter_query"))
    def update_summary(filter_type: str, filter_query: Optional[str] = None):
        try:
            return summary_text(shelter, filter_type, filter_query)
        except ShelterDatabaseError:
            return "The database is unavailable. Check the connection settings."

    @app.callback(Output("graph-id", "children"), Input("filter-type", "value"),
                  Input("datatable-id", "filter_query"))
    def update_graph(filter_type: str, filter_query: Optional[str] = None):
        # MongoDB counts the breeds for every matching animal, not just the
        # 10 rows on the current page.
        try:
            rows = shelter.aggregate(breed_distribution(combined_query(filter_type, filter_query)))
        except ValueError:
            return [html.Div("No data available for chart")]
        except ShelterDatabaseError:
            return [html.Div("Chart unavailable: the database could not be reached")]
        figure = breed_figure(rows, "Top 10 Breed Distribution")
        return [dcc.Graph(figure=figure)] if figure else [html.Div("No data available for chart")]

    @app.callback(Output("map-id", "children"),
                  Input("datatable-id", "derived_virtual_data"),
                  Input("datatable-id", "derived_virtual_selected_rows"))
    def update_map(view, selected):
        return map_children(view, selected)

    return app


def main() -> None:
    logging.basicConfig(level=logging.INFO)
    shelter = AnimalShelter()
    app = create_app(shelter)
    app.run(debug=os.environ.get("DASH_DEBUG") == "1")


if __name__ == "__main__":
    main()
