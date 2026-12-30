import { emptyResume, ResumeData } from "@/types/resume";

export async function extractText(file: File): Promise<string> {
  if (file.type === "application/pdf" || file.name.toLowerCase().endsWith(".pdf")) {
    const pdfjs = await import("pdfjs-dist");
    // worker
    (pdfjs as any).GlobalWorkerOptions.workerSrc = "/pdf.worker.min.mjs";
    const buf = await file.arrayBuffer();
    const doc = await (pdfjs as any).getDocument({ data: buf }).promise;
    let text = "";
    for (let i = 1; i <= doc.numPages; i++) {
      const page = await doc.getPage(i);
      const content = await page.getTextContent();
      text += content.items.map((it: any) => it.str).join(" ") + "\n";
    }
    return text;
  }
  return await file.text();
}

export function parseResumeText(text: string): Partial<ResumeData> {
  const data: Partial<ResumeData> = { ...emptyResume };
  const lines = text.split(/\n+/).map((l) => l.trim()).filter(Boolean);

  // email
  const emailMatch = text.match(/[A-Z0-9._%+-]+@[A-Z0-9.-]+\.[A-Z]{2,}/i);
  if (emailMatch) data.email = emailMatch[0];
  // phone
  const phoneMatch = text.match(/(\+?\d[\d\s\-()]{7,}\d)/);
  if (phoneMatch) data.phone = phoneMatch[0].trim();
  // website
  const urlMatch = text.match(/(https?:\/\/[^\s]+|linkedin\.com\/[^\s]+)/i);
  if (urlMatch) data.website = urlMatch[0];

  // name: first non-empty line that isn't email/phone
  for (const l of lines) {
    if (l.includes("@") || /^\+?\d/.test(l)) continue;
    if (l.length > 2 && l.length < 60) { data.name = l; break; }
  }

  // section splitting
  const sections: Record<string, string[]> = {};
  let current = "summary";
  sections[current] = [];
  const headingMap: Record<string, string> = {
    summary: "summary", profile: "summary", objective: "summary",
    experience: "experience", work: "experience", employment: "experience",
    education: "education",
    skills: "skills",
    projects: "projects",
    certifications: "certifications", certificates: "certifications",
    languages: "languages",
  };
  for (const l of lines) {
    const low = l.toLowerCase().replace(/[^a-z]/g, "");
    let matched = false;
    for (const [h, key] of Object.entries(headingMap)) {
      if (low === h || low.startsWith(h)) { current = key; sections[current] = sections[current] || []; matched = true; break; }
    }
    if (!matched) {
      sections[current] = sections[current] || [];
      sections[current].push(l);
    }
  }

  if (sections.summary) data.summary = sections.summary.join(" ").slice(0, 400);
  if (sections.skills) data.skills = sections.skills.join(", ").replace(/[,;]\s*/g, ", ").slice(0, 300);
  if (sections.languages) data.languages = sections.languages.join(", ").slice(0, 200);
  if (sections.certifications) data.certifications = sections.certifications.join(", ").slice(0, 200);

  // experience: crude — each line as a bullet under one entry
  if (sections.experience && sections.experience.length) {
    data.experience = [{
      id: Math.random().toString(36).slice(2, 9),
      company: "",
      role: data.title || "",
      start: "",
      end: "",
      description: sections.experience.slice(0, 8).join(" "),
    }];
  }

  if (sections.education && sections.education.length) {
    data.education = [{
      id: Math.random().toString(36).slice(2, 9),
      school: sections.education[0] || "",
      degree: sections.education[1] || "",
      start: "",
      end: "",
    }];
  }

  if (sections.projects && sections.projects.length) {
    data.projects = [{
      id: Math.random().toString(36).slice(2, 9),
      name: sections.projects[0] || "",
      link: "",
      description: sections.projects.slice(1, 4).join(" "),
    }];
  }

  return data;
}