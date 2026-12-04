# Student Management System

A beginner-to-intermediate full-stack project: HTML + CSS + JavaScript frontend with a Java (no libraries) REST API backend.

## Features
- Add, view, edit and delete students (full CRUD)
- Live search, course filter and sorting
- Form validation (name, email, phone, GPA, duplicate email)
- Dashboard stats: total students, courses, average GPA
- Works offline too: if the Java server isn't running, data is kept in browser localStorage

## Project structure
```
student-management-system/
├── backend/
│   └── StudentServer.java   # Java HttpServer: REST API + serves the frontend
├── frontend/
│   ├── index.html
│   ├── style.css
│   └── script.js
└── README.md
```

## Run with the Java backend (recommended)
Requires JDK 11 or newer. Run these from the project root (the folder containing `backend` and `frontend`):

```
javac -d out backend/StudentServer.java
java -cp out StudentServer
```
Open http://localhost:8080 (use `java -cp out StudentServer 9000` for another port).

## Run frontend only
Open `frontend/index.html` in a browser. It switches to localStorage automatically.

## REST API
| Method | URL | Description |
|--------|-----|-------------|
| GET | /api/students | List all |
| GET | /api/students/{id} | Get one |
| POST | /api/students | Create |
| PUT | /api/students/{id} | Update |
| DELETE | /api/students/{id} | Delete |

Student JSON: `{ "name", "email", "phone", "course", "year", "gpa" }`

Server data is in memory and resets on restart.

## Ideas to extend
- Save to a file or a database (JDBC + SQLite/MySQL)
- Add login, attendance, marks or pagination
