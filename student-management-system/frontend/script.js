// Student Management System - frontend logic.
// Talks to the Java REST API. If the API is unreachable (e.g. you opened index.html
// directly), it falls back to localStorage so the app still works.

const API = "/api/students";
const LS_KEY = "sms_students";
const $ = (id) => document.getElementById(id);

let students = [];
let editingId = null;
let offline = false;

// ---------- Data layer ----------
const seed = () => [
  { id: "1", name: "Aarav Kumar", email: "aarav@example.com", phone: "9876543210", course: "Computer Science", year: "2", gpa: "8.6" },
  { id: "2", name: "Meera Nair", email: "meera@example.com", phone: "9123456780", course: "Electronics", year: "3", gpa: "9.1" },
];
const saveLocal = () => localStorage.setItem(LS_KEY, JSON.stringify(students));

async function loadStudents() {
  try {
    const res = await fetch(API);
    if (!res.ok) throw new Error("bad response");
    students = await res.json();
    offline = false;
  } catch {
    offline = true;
    students = JSON.parse(localStorage.getItem(LS_KEY) || "null") || seed();
    saveLocal();
  }
  $("mode").textContent = offline ? "Offline mode (browser storage)" : "Connected to Java server";
  render();
}

async function createStudent(data) {
  if (offline) {
    const id = String(Math.max(0, ...students.map((s) => +s.id)) + 1);
    students.push({ ...data, id });
    return saveLocal();
  }
  await request("POST", API, data);
  await loadStudents();
}

async function updateStudent(id, data) {
  if (offline) {
    students = students.map((s) => (s.id === id ? { ...data, id } : s));
    return saveLocal();
  }
  await request("PUT", `${API}/${id}`, data);
  await loadStudents();
}

async function deleteStudent(id) {
  if (offline) {
    students = students.filter((s) => s.id !== id);
    return saveLocal();
  }
  await request("DELETE", `${API}/${id}`);
  await loadStudents();
}

async function request(method, url, body) {
  const res = await fetch(url, {
    method,
    headers: { "Content-Type": "application/json" },
    body: body ? JSON.stringify(body) : undefined,
  });
  const json = await res.json().catch(() => ({}));
  if (!res.ok) throw new Error(json.error || "Request failed");
  return json;
}

// ---------- Rendering ----------
const esc = (s) => String(s ?? "").replace(/[&<>"']/g, (c) => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));

function visibleStudents() {
  const q = $("search").value.trim().toLowerCase();
  const course = $("filterCourse").value;
  const sort = $("sortBy").value;
  let list = students.filter((s) =>
    (!course || s.course === course) &&
    (!q || [s.name, s.email, s.course, s.phone].some((v) => String(v).toLowerCase().includes(q)))
  );
  list.sort((a, b) => {
    if (sort === "gpa") return (parseFloat(b.gpa) || 0) - (parseFloat(a.gpa) || 0);
    if (sort === "year") return (+a.year || 0) - (+b.year || 0);
    return a.name.localeCompare(b.name);
  });
  return list;
}

function render() {
  // Course filter options (keep current selection)
  const current = $("filterCourse").value;
  const courses = [...new Set(students.map((s) => s.course))].sort();
  $("filterCourse").innerHTML = `<option value="">All courses</option>` +
    courses.map((c) => `<option ${c === current ? "selected" : ""}>${esc(c)}</option>`).join("");

  const list = visibleStudents();
  $("tbody").innerHTML = list.map((s) => `
    <tr>
      <td>${esc(s.id)}</td>
      <td>${esc(s.name)}</td>
      <td>${esc(s.email)}</td>
      <td><span class="pill">${esc(s.course)}</span></td>
      <td>${esc(s.year)}</td>
      <td>${esc(s.gpa || "-")}</td>
      <td>
        <button class="row-btn edit" data-action="edit" data-id="${esc(s.id)}">Edit</button>
        <button class="row-btn del" data-action="delete" data-id="${esc(s.id)}">Delete</button>
      </td>
    </tr>`).join("");
  $("empty").hidden = list.length > 0;

  // Stats
  const gpas = students.map((s) => parseFloat(s.gpa)).filter((n) => !isNaN(n));
  $("statTotal").textContent = students.length;
  $("statCourses").textContent = courses.length;
  $("statGpa").textContent = gpas.length ? (gpas.reduce((a, b) => a + b, 0) / gpas.length).toFixed(2) : "0.0";
}

// ---------- Form ----------
function readForm() {
  return {
    name: $("name").value.trim(),
    email: $("email").value.trim(),
    phone: $("phone").value.trim(),
    course: $("course").value,
    year: $("year").value,
    gpa: $("gpa").value.trim(),
  };
}

function validate(d) {
  if (!d.name) return "Name is required.";
  if (!/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(d.email)) return "Enter a valid email address.";
  if (d.phone && !/^[0-9+\-\s]{7,15}$/.test(d.phone)) return "Phone number looks invalid.";
  if (!d.course) return "Please select a course.";
  if (d.gpa && (isNaN(d.gpa) || d.gpa < 0 || d.gpa > 10)) return "GPA must be between 0 and 10.";
  const dup = students.find((s) => s.email.toLowerCase() === d.email.toLowerCase() && s.id !== editingId);
  if (dup) return "A student with this email already exists.";
  return null;
}

function resetForm() {
  editingId = null;
  $("studentForm").reset();
  $("formTitle").textContent = "Add student";
  $("saveBtn").textContent = "Add student";
  $("cancelBtn").hidden = true;
  $("formError").hidden = true;
}

$("studentForm").addEventListener("submit", async (e) => {
  e.preventDefault();
  const data = readForm();
  const err = validate(data);
  $("formError").hidden = !err;
  if (err) { $("formError").textContent = err; return; }
  try {
    if (editingId) { await updateStudent(editingId, data); toast("Student updated"); }
    else { await createStudent(data); toast("Student added"); }
    resetForm();
    render();
  } catch (ex) {
    $("formError").hidden = false;
    $("formError").textContent = ex.message;
  }
});

$("cancelBtn").addEventListener("click", resetForm);

// ---------- Table actions (event delegation) ----------
$("tbody").addEventListener("click", async (e) => {
  const btn = e.target.closest("button[data-action]");
  if (!btn) return;
  const id = btn.dataset.id;
  const s = students.find((x) => x.id === id);
  if (!s) return;

  if (btn.dataset.action === "edit") {
    editingId = id;
    $("name").value = s.name; $("email").value = s.email; $("phone").value = s.phone;
    $("course").value = s.course; $("year").value = s.year; $("gpa").value = s.gpa;
    $("formTitle").textContent = `Edit student #${id}`;
    $("saveBtn").textContent = "Save changes";
    $("cancelBtn").hidden = false;
    window.scrollTo({ top: 0, behavior: "smooth" });
  } else if (confirm(`Delete ${s.name}?`)) {
    try { await deleteStudent(id); toast("Student deleted"); render(); }
    catch (ex) { toast(ex.message); }
  }
});

["search", "filterCourse", "sortBy"].forEach((id) => $(id).addEventListener("input", render));

// ---------- Toast ----------
let toastTimer;
function toast(msg) {
  const t = $("toast");
  t.textContent = msg;
  t.classList.add("show");
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => t.classList.remove("show"), 2200);
}

loadStudents();
