import { useBuildRouteParams } from '../../../hooks/useRouteParams';

/**
 * Shows the build number at the top of the build page
 */
export const BuildNumber = () => {
  const { build } = useBuildRouteParams();
  return <>{build}</>;
};
