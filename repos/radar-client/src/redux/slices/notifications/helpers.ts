export const normalizeEmails = (emails: string | null) => {
  if (emails == null || !String(emails).trim()) {
    return null;
  }
  return String(emails)
    .split(/[\n\s,]+/)
    .filter(Boolean)
    .join(', ');
};
