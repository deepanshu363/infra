import { FaExternalLinkAlt } from 'react-icons/fa';
import { ReactNode } from 'react';
import { ShowIf } from './Show';

type ExternalLinkProps = {
  icon?: boolean;
  href: string;
  children?: ReactNode;
};

/**
 * A link that should open in a new browser tab
 *
 * @param props The component props
 * @param props.href The target of the link
 * @param props.icon Whether to display an icon next to the link
 * @param props.children The text to display
 */
export const ExternalLink = ({ href, icon = false, children }: ExternalLinkProps) => {
  if (!children) {
    children = href;
  }
  return (
    <a href={href} rel="noopener noreferrer" target="_blank">
      <ShowIf value={icon}>
        <FaExternalLinkAlt className="text-primary" style={{ marginRight: 5 }} />
      </ShowIf>
      {children}
    </a>
  );
};
