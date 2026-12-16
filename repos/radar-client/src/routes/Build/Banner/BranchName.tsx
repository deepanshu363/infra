import { useBuildRouteParams } from '../../../hooks/useRouteParams';

/**
 * Shows the branch name at the top of the build page
 */
export const BranchName = () => {
  const { branch } = useBuildRouteParams();
  return <span title={branch}>{branch}</span>;
};
