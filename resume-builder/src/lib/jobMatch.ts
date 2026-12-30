const STOP = new Set([
  "the","a","an","and","or","but","in","on","at","to","for","of","with","by","from","as","is","are","was","were","be","been","being","have","has","had","do","does","did","will","would","could","should","may","might","can","this","that","these","those","i","you","he","she","it","we","they","me","him","her","us","them","my","your","his","its","our","their","what","which","who","whom","whose","where","when","why","how","all","any","both","each","few","more","most","other","some","such","no","not","only","own","same","so","than","too","very","just","about","into","over","after","before","between","under","above","up","down","out","off","then","once","here","there","also","etc",
]);

export function keywords(text: string): string[] {
  const words = text.toLowerCase().replace(/[^a-z0-9+#.\s-]/g, " ").split(/\s+/);
  const set = new Set<string>();
  for (const w of words) {
    const t = w.trim();
    if (t.length < 3) continue;
    if (STOP.has(t)) continue;
    set.add(t);
  }
  // also bigrams
  const toks = words.filter((w) => w.trim().length >= 3 && !STOP.has(w.trim()));
  for (let i = 0; i < toks.length - 1; i++) {
    set.add(toks[i] + " " + toks[i + 1]);
  }
  return Array.from(set);
}

export function jobMatch(resumeText: string, jobText: string) {
  const jobKw = keywords(jobText);
  const resumeKw = new Set(keywords(resumeText));
  const matched = jobKw.filter((k) => resumeKw.has(k));
  const missing = jobKw.filter((k) => !resumeKw.has(k));
  const score = jobKw.length ? Math.round((matched.length / jobKw.length) * 100) : 0;
  return { score, matched: matched.slice(0, 40), missing: missing.slice(0, 40), total: jobKw.length };
}

export function resumeToText(data: any): string {
  const parts: string[] = [];
  parts.push(data.name, data.title, data.summary);
  (data.experience || []).forEach((e: any) => parts.push(e.company, e.role, e.description));
  (data.education || []).forEach((e: any) => parts.push(e.school, e.degree));
  (data.projects || []).forEach((p: any) => parts.push(p.name, p.description));
  parts.push(data.skills, data.languages, data.certifications);
  return parts.filter(Boolean).join(" ");
}