import { ExternalLink } from '../../Utility/ExternalLink';
import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';

/**
 * Displays the link to the Artifactory URL or an error message
 * for a build that doesn't have the console log available
 */
export const ArtifactoryLink = () => {
  const artifactoryUrl = useAppSelector(state => state.build.record.data.ArtifactoryURL);
  if (artifactoryUrl) {
    return (
      <div style={{ margin: 15, marginTop: 0 }}>
        <ExternalLink icon href={artifactoryUrl}>
          View log file in Artifactory
        </ExternalLink>
      </div>
    );
  } else {
    return (
      <Message variant="danger" style={{ margin: 15, marginTop: 0 }}>
        Artifactory URL not available.
      </Message>
    );
  }
};
