import { ExternalLink } from '../../../Utility/ExternalLink';
import { useAppSelector } from '../../../../hooks/useSelector';

/**
 * Displays the location of the artifacts for a build
 */
export const ArtifactLocation = () => {
  const artifactoryURL = useAppSelector(state => state.build.record.data.ArtifactoryURL);
  const fileshareArtifact = useAppSelector(state => state.build.record.data.BuildArtifactFileshare);
  if (artifactoryURL) {
    return (
      <ExternalLink icon href={artifactoryURL}>
        Open
      </ExternalLink>
    );
  } else if (fileshareArtifact) {
    return <>{fileshareArtifact.FullPath}</>;
  } else {
    return <>{'\u2013'}</>;
  }
};
