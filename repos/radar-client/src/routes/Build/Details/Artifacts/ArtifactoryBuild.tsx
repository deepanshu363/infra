import { Link } from '../../Common/Link';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays the url of the artifactory build
 */
export const ArtifactoryBuild = () => {
  const url = useAppSelector(state => state.build.record.data.ArtifactoryBuildURL);
  return <Link href={url} />;
};
