import { ResumeData } from "@/types/resume";

export type AtsCheck = { label: string; status: "pass" | "warn" | "fail"; tip: string };

export function atsScore(data: ResumeData): { score: number; checks: AtsCheck[] } {
  const checks: AtsCheck[] = [];
  let points = 0;
  const total = 10; // each check ~10 points

  // 1. Name
  if (data.name.trim()) { checks.push({ label: "Name present", status: "pass", tip: "Good." }); points += 10; }
  else { checks.push({ label: "Name present", status: "fail", tip: "Add your full name." }); }

  // 2. Email
  const emailOk = /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(data.email);
  if (emailOk) { checks.push({ label: "Valid email", status: "pass", tip: "Good." }); points += 10; }
  else { checks.push({ label: "Valid email", status: "fail", tip: "Add a valid email address." }); }

  // 3. Phone
  if (data.phone.trim().length >= 7) { checks.push({ label: "Phone present", status: "pass", tip: "Good." }); points += 10; }
  else { checks.push({ label: "Phone present", status: "fail", tip: "Add a phone number." }); }

  // 4. Location
  if (data.location.trim()) { checks.push({ label: "Location present", status: "pass", tip: "Good." }); points += 10; }
  else { checks.push({ label: "Location present", status: "warn", tip: "Add city/country." }); points += 5; }

  // 5. Summary length
  const sumWords = data.summary.trim().split(/\s+/).filter(Boolean).length;
  if (sumWords >= 20 && sumWords <= 60) { checks.push({ label: "Summary length (20-60 words)", status: "pass", tip: "Good." }); points += 10; }
  else if (sumWords > 0) { checks.push({ label: "Summary length (20-60 words)", status: "warn", tip: `Currently ${sumWords} words. Aim for 20-60.` }); points += 5; }
  else { checks.push({ label: "Summary present", status: "fail", tip: "Add a short professional summary." }); }

  // 6. Experience
  if (data.experience.length >= 1) {
    const hasDesc = data.experience.every((e) => e.description.trim().length > 10);
    const hasNumbers = data.experience.some((e) => /\d/.test(e.description));
    if (hasDesc && hasNumbers) { checks.push({ label: "Experience with quantified bullets", status: "pass", tip: "Good." }); points += 10; }
    else if (hasDesc) { checks.push({ label: "Experience with quantified bullets", status: "warn", tip: "Add numbers/metrics to bullets." }); points += 6; }
    else { checks.push({ label: "Experience descriptions", status: "warn", tip: "Add descriptions to each role." }); points += 4; }
  } else {
    checks.push({ label: "Experience present", status: "fail", tip: "Add at least one work experience." });
  }

  // 7. Education
  if (data.education.length >= 1) { checks.push({ label: "Education present", status: "pass", tip: "Good." }); points += 10; }
  else { checks.push({ label: "Education present", status: "warn", tip: "Add education." }); points += 4; }

  // 8. Skills
  const skills = data.skills.split(",").map((s) => s.trim()).filter(Boolean);
  if (skills.length >= 5) { checks.push({ label: "Skills (5+)", status: "pass", tip: "Good." }); points += 10; }
  else if (skills.length > 0) { checks.push({ label: "Skills (5+)", status: "warn", tip: `Only ${skills.length}. Add more relevant skills.` }); points += 5; }
  else { checks.push({ label: "Skills present", status: "fail", tip: "Add skills." }); }

  // 9. Dates format
  const allDates = [...data.experience, ...data.education].flatMap((e) => [e.start, e.end]);
  const hasDates = allDates.every((d) => d.trim().length > 0 || true);
  const missingDates = [...data.experience, ...data.education].some((e) => !e.start.trim());
  if (!missingDates && data.experience.length + data.education.length > 0) { checks.push({ label: "Dates filled", status: "pass", tip: "Good." }); points += 10; }
  else if (data.experience.length + data.education.length > 0) { checks.push({ label: "Dates filled", status: "warn", tip: "Fill start/end dates for all entries." }); points += 5; }

  // 10. Length (approx words)
  const allText = [data.summary, ...data.experience.map((e) => e.description), ...data.projects.map((p) => p.description)].join(" ");
  const words = allText.split(/\s+/).filter(Boolean).length;
  if (words >= 200 && words <= 700) { checks.push({ label: "Length (200-700 words)", status: "pass", tip: "Good single-page length." }); points += 10; }
  else if (words > 0) { checks.push({ label: "Length (200-700 words)", status: "warn", tip: `Currently ~${words} words. Aim for 200-700.` }); points += 5; }

  const score = Math.round((points / (total * 10)) * 100);
  return { score, checks };
}