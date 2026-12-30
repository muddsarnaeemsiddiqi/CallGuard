const WEAK = [
  "responsible for", "duties included", "worked on", "helped", "assisted",
  "was in charge of", "tasked with", "involved in", "participated in",
];

export function weakPhrases(text: string): string[] {
  const lower = text.toLowerCase();
  return WEAK.filter((w) => lower.includes(w));
}

export const BULLET_SUGGESTIONS: Record<string, string[]> = {
  "software engineer": [
    "Built and shipped features used by 10k+ users, improving engagement by 25%.",
    "Reduced API latency by 40% through caching and query optimization.",
    "Led migration to microservices, cutting deploy time from 2h to 15min.",
    "Mentored 3 junior developers and ran code reviews across the team.",
  ],
  "marketing": [
    "Grew organic traffic by 60% in 6 months through SEO and content strategy.",
    "Managed $50k ad budget, achieving 3.2x ROAS across campaigns.",
    "Launched email campaigns reaching 20k subscribers with 28% open rate.",
  ],
  "sales": [
    "Closed $1.2M in new business revenue, exceeding quota by 130%.",
    "Built pipeline of 80+ qualified leads per quarter.",
    "Reduced sales cycle from 45 to 28 days through process improvements.",
  ],
  "designer": [
    "Redesigned checkout flow, increasing conversion by 18%.",
    "Created design system used across 12 product screens.",
    "Conducted 20+ user interviews to inform product decisions.",
  ],
  "data": [
    "Built dashboards tracking 15 KPIs for leadership reporting.",
    "Automated data pipeline, saving 10 hours/week of manual work.",
    "Improved model accuracy from 82% to 91% via feature engineering.",
  ],
  "general": [
    "Delivered projects on time and under budget.",
    "Improved process efficiency by 20% through automation.",
    "Collaborated with cross-functional teams to ship features.",
  ],
};

export function suggestBullets(role: string): string[] {
  const r = role.toLowerCase();
  for (const key of Object.keys(BULLET_SUGGESTIONS)) {
    if (r.includes(key.split(" ")[0])) return BULLET_SUGGESTIONS[key];
  }
  return BULLET_SUGGESTIONS.general;
}