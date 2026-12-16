import { ArtifactLocation } from './ArtifactLocation';
import { ArtifactoryBuild } from './ArtifactoryBuild';
import { Cell } from '../../Common/Cell';
import { ConfluenceLink } from '../../../Common/ConfluenceLink';
import { Retain } from './Retain';
import { Retainable } from './Values/Retainable';
import { Retained } from './Values/Retained';
import { Section } from '../../Common/Section';
import { useAppSelector } from '../../../../hooks/useSelector';
import { WithLoading } from '../../../Utility/WithLoading';

export const Artifacts = () => {
  const error = useAppSelector(state => Boolean(state.build.record.error));
  if (error) {
    return null;
  }
  return (
    <Section
      title="Artifacts"
      help="Information about the artifacts that were produced by the build."
    >
      <WithLoading what="details" selector={state => state.build.record.fetching} error={() => ''}>
        <Cell
          title="Artifacts location"
          help="Location of the artifacts produced by the build. This can be a link to Artifactory or the path to their location on a file share."
        >
          <ArtifactLocation />
        </Cell>
        <Cell title="Artifactory build" help="Link to the build page in Artifactory, if available.">
          <ArtifactoryBuild />
        </Cell>
        <Retained />
        <Retainable />
        <div style={{ padding: '7px 15px' }}>
          <Retain />
        </div>
        <div style={{ textAlign: 'right', padding: '0 15px 7px 15px', marginBottom: 15 }}>
          <ConfluenceLink icon url="DATA_RETENTION">
            View data retention policy
          </ConfluenceLink>
        </div>
      </WithLoading>
    </Section>
  );
};
