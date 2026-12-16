import { Link } from 'wouter';
import { ExternalLink } from '../Utility/ExternalLink';

/**
 * Render a link to the build
 * If env is production, push the URL in current tab, otherwise open link in a new tab
 */
export const BuildLink = () => {
  const buildNumber = `${import.meta.env.VITE_APP_BRANCH}.${import.meta.env.VITE_APP_BUILD_NUMBER}`;
  const buildLink = encodeURI(
    `/Product/${import.meta.env.VITE_APP_PRODUCT}/Builds/${import.meta.env.VITE_APP_COMPONENT}/${
      import.meta.env.VITE_APP_COMPONENT_VERSION
    }/${import.meta.env.VITE_APP_BRANCH}/${import.meta.env.VITE_APP_BUILD_NUMBER}`,
  );
  if (import.meta.env.VITE_APP_BUILD_NUMBER) {
    if (import.meta.env.VITE_ENVIRONMENT === 'production') {
      return (
        <>
          {' '}
          build <Link to={buildLink}>{buildNumber}</Link>
        </>
      );
    } else {
      return (
        <>
          {' '}
          build{' '}
          <ExternalLink href={`https://radar.orbit.corp.entsec.com${buildLink}`}>
            {buildNumber}
          </ExternalLink>
        </>
      );
    }
  }
  return null;
};
