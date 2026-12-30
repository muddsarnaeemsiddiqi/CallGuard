export type Experience = {
  id: string;
  company: string;
  role: string;
  start: string;
  end: string;
  description: string;
};

export type Education = {
  id: string;
  school: string;
  degree: string;
  start: string;
  end: string;
};

export type Project = {
  id: string;
  name: string;
  link: string;
  description: string;
};

export type ResumeData = {
  name: string;
  title: string;
  email: string;
  phone: string;
  location: string;
  website: string;
  photo: string; // data URL
  summary: string;
  experience: Experience[];
  education: Education[];
  projects: Project[];
  skills: string;
  languages: string;
  certifications: string;
  accent: string;
  template: TemplateId;
  sections: string[];
  hidden: string[];
  coverLetter: string;
};

export const emptyResume: ResumeData = {
  name: "",
  title: "",
  email: "",
  phone: "",
  location: "",
  website: "",
  photo: "",
  summary: "",
  experience: [],
  education: [],
  projects: [],
  skills: "",
  languages: "",
  certifications: "",
  accent: "#2563eb",
  template: "modern",
  sections: ["summary", "experience", "education", "projects", "skills", "languages", "certifications"],
  hidden: [],
  coverLetter: "",
};

export type TemplateId =
  | "classic"
  | "modern"
  | "minimal"
  | "creative"
  | "professional"
  | "executive";

export const TEMPLATES: { id: TemplateId; name: string; desc: string }[] = [
  { id: "modern", name: "Modern", desc: "Clean sidebar with accent color" },
  { id: "classic", name: "Classic", desc: "Traditional single column" },
  { id: "minimal", name: "Minimal", desc: "Lots of white space" },
  { id: "creative", name: "Creative", desc: "Bold header with photo" },
  { id: "professional", name: "Professional", desc: "Two column, corporate" },
  { id: "executive", name: "Executive", desc: "Elegant serif style" },
];

export const ACCENTS = [
  "#2563eb", "#7c3aed", "#059669", "#dc2626", "#ea580c", "#0891b2", "#1f2937",
];

export const SECTION_LABELS: Record<string, string> = {
  summary: "Summary",
  experience: "Experience",
  education: "Education",
  projects: "Projects",
  skills: "Skills",
  languages: "Languages",
  certifications: "Certifications",
};

export const DEFAULT_SECTIONS = ["summary", "experience", "education", "projects", "skills", "languages", "certifications"];