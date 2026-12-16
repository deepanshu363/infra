import { ExternalLink } from '../Utility/ExternalLink';

const LINKS = {
  AUTHORISATION: 'lABFJw',
  AV_SCAN: '5j9FJw',
  CONTACT_US: '_gBFJw',
  DATA_RETENTION: 'PgBFJw',
  DEPENDENCIES: 'MQBFJw',
  DOCKER: 'bypFJw',
  INTRODUCTION: 'LQBFJw',
  KPI: 'XgBFJw',
  LAUNCHPAD: 'YgBFJw',
  MILESTONES: 'YQBFJw',
  RELEASE_NOTES: 'sQFFJw',
  SIGNING: 'VD9FJw',
  TRIGGERS: 'WgBFJw',
  VAULT: 'vzxFJw',
};

type ConfluenceLinkProps = {
  icon?: boolean;
  url: keyof typeof LINKS;
  children: string;
};

/**
 * Returns the full URL of a Confluence page.
 *
 * @param url The key for the `LINKS` object.
 * @returns The full URL of a Confluence page.
 */
export const getConfluenceUrl = (url: keyof typeof LINKS) =>
  `https://enterprisetools.atlassian.net/wiki/x/${LINKS[url]}`;

/**
 * A link to a confluence page
 *
 * @param props The component props
 * @param props.icon Whether to display an "external link" icon
 * @param props.url The key for the `LINKS` object
 */
export const ConfluenceLink = ({ icon, url, children }: ConfluenceLinkProps) => (
  <ExternalLink icon={icon} href={getConfluenceUrl(url)}>
    {children}
  </ExternalLink>
);
