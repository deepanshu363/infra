/**
 * Turns the title of a page into a hash that will be used for routing to that page
 *
 * @param title The title of the page
 * @returns A string derived from the title, to be used as a hash
 */
export const titleToHash = (title: string) => '#' + title.trim().toLowerCase().split(' ').pop();
