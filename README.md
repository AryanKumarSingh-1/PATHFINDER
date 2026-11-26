PATHFINDER-X

Intelligent Route Planning & Urban Network Intelligence

Navigate smarter. Analyze deeper. Explore cities differently.

PATHFINDER-X is a road-network routing and urban visualization platform that brings together intelligent pathfinding algorithms, real-world OpenStreetMap (OSM) data, and an interactive mapping experience.

Powered by a Java-based routing engine and a modern web interface, PATHFINDER-X enables users to explore road networks, calculate optimal routes, compare alternative paths, and experience a simulated urban environment.

It combines algorithmic problem-solving with geographic visualization in one integrated platform.

---

Overview

PATHFINDER-X is built around two complementary experiences:

Experience| Purpose
Real Map| Real-world road-network exploration and route computation using OpenStreetMap data
Demo City| An independent simulated urban environment for interactive city visualization

The platform separates routing logic, geographic data processing, and frontend visualization to maintain a clear system architecture.

---

Core Capabilities

01. Intelligent Pathfinding

Explore and compare routes using established graph-search algorithms.

- Dijkstra's shortest-path algorithm
- A* search algorithm
- Route cost calculation
- Alternative route comparison
- Performance and comparison metrics

02. Real-World Geographic Data

Use OpenStreetMap data to construct and visualize road networks.

- OSM data processing
- Road-network graph construction
- Geographic data handling
- Road snapping
- Map visualization datasets

03. Dynamic Road Network Handling

Explore routing scenarios with changing road-network conditions.

- Runtime road closures
- Route recalculation based on network changes
- Backend-managed routing logic

04. Interactive Visualization

A frontend experience designed to make road-network information easier to explore.

- Interactive map interface
- Backend-generated route visualization
- Geographic context and map data
- Separate Real Map and Demo City workspaces

---

Two Experiences. One Platform.

1. Real Map — Real-World Route Intelligence

The primary workspace uses processed OpenStreetMap data and the Java backend to construct and analyze real-world road networks.

Key capabilities:

- Road-network graph construction
- Dijkstra and A* pathfinding
- Route costs and comparison metrics
- Road snapping
- Runtime road closures
- Interactive route visualization

The Java backend owns the routing computations. The frontend displays the routes and geographic data returned by the backend.

2. Demo City — Aethelgard

An independent simulated city experience designed to demonstrate urban visualization in a separate environment.

Aethelgard provides a dedicated city scene that complements the real-world routing workspace.

- Standalone HTML-based experience
- Integrated into the application through an iframe
- Independent from the real-world OSM routing engine
- Accessible through the application header

Users can switch between Real Map and Demo City without reloading the application. Real Map is selected by default.

---

Technology Stack

Component| Technology
Backend| Java 17+
API Framework| Javalin
Pathfinding| Dijkstra, A*
Frontend| TypeScript
Frontend Tooling| Vite
Geographic Data| OpenStreetMap
Data Formats| JSON, GeoJSON
Build System| Maven Wrapper, npm

---

System Architecture

PATHFINDER-X follows a modular architecture that separates geographic data processing, backend computation, and frontend presentation.

flowchart TD
    A["OpenStreetMap Data"] --> B["OSM Data Processing"]
    B --> C["Processed Graph & Geographic Data"]
    C --> D["Java Backend"]
    D --> E["Routing Algorithms"]
    E --> F["Dijkstra & A*"]
    F --> G["Route Results & Metrics"]
    G --> H["Interactive Frontend"]

    H --> I["Real Map Experience"]
    H --> J["Demo City Experience"]

    J --> K["Aethelgard - Standalone HTML"]

Architecture Responsibilities

Java Backend

- OSM graph construction
- Routing algorithms
- Route costs
- Road snapping
- Comparison metrics
- Runtime road closures

Data Processing Pipeline

- Processes saved OSM XML
- Generates processed graph data
- Produces geographic visualization datasets

Frontend

- Interactive user interface
- Map and geographic visualization
- Displays backend-returned routes and data
- Provides the Real Map / Demo City experience selector

Demo City

- Independent simulated city experience
- Loaded through a standalone HTML document
- Separate from the real-world routing engine

---

Getting Started

Follow these instructions to run PATHFINDER-X locally.

Prerequisites

Make sure the following are installed:

- JDK 17 or newer
- Node.js 20.19+ or 22.12+
- npm
- Git

The project includes a Maven Wrapper, so a separate global Maven installation is not required.

1. Clone the Repository

git clone https://github.com/AryanKumarSingh-1/PATHFINDER.git
cd PATHFINDER

2. Process Geographic Data

From the project root, run:

scripts/process-osm.bat

This rebuilds the processed graph and geographic display datasets from the saved OSM XML.

3. Start the Java Backend

Open a terminal at the project root:

mvnw.cmd compile exec:java

The backend runs at:

"http://127.0.0.1:7070"

4. Start the Frontend

Open a second terminal:

cd frontend
npm install
npm run dev

Open the application at:

"http://127.0.0.1:5173"

The Vite development server proxies API requests to the Java backend.

Alternative: Production-Style Local Run

From the project root:

run.bat

This builds the frontend and serves it through the Java backend.

---

Project Documentation

The following project documents provide additional technical details:

Document| Description
"PATHFINDER_X_FINAL_V3.md"| Authoritative project requirements and design
"docs/requirements-traceability.md"| Requirement-to-module mapping and implementation status
"PATHFINDER_X_VISUAL_REFERENCES/"| Approved visual design references

---

Project Team

Developed collaboratively by a four-member Java project team.

Project: PATHFINDER-X
Domain: Algorithms, Geographic Data Processing, Route Planning & Visualization

---

Vision

PATHFINDER-X brings together graph theory, geographic data, and interactive software engineering to create a unified platform for exploring road networks and urban environments.

From algorithms to real-world networks — where every route tells a story.

---

PATHFINDER-X | Intelligent Route Planning & Urban Network Intelligence
