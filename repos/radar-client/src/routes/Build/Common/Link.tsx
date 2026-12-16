import { ExternalLink } from '../../Utility/ExternalLink';

type LinkProps = {
  href: string;
};

export const Link = ({ href }: LinkProps) => {
  if (!href) {
    return <>{'\u2013'}</>;
  }
  return (
    <ExternalLink icon href={href}>
      Open
    </ExternalLink>
  );
};
