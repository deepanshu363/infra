import { Cell } from '../Common/Cell';
import { Defects } from './Defects';
import { ExternalLink } from '../../Utility/ExternalLink';
import { Grid } from '../Common/Grid';
import { shallowEqual } from 'react-redux';
import { useAppSelector } from '../../../hooks/useSelector';

export const Scan = () => {
  const scan = useAppSelector(
    state => state.build.coverity.data[state.build.coverity.selected],
    shallowEqual,
  );
  if (!scan) {
    return null;
  } else {
    return (
      <div>
        <Grid style={{ marginTop: 0 }}>
          <Cell title="Build target">{scan.BuildTarget}</Cell>
          <Cell title="Files analyzed">{scan.FilesAnalyzed}</Cell>
          <Cell title="Functions analyzed">{scan.FunctionsAnalyzed}</Cell>
          <Cell title="Lines analyzed">{scan.TotalLOCAnalyzed}</Cell>
          <Cell title="Paths analyzed">{scan.PathsAnalyzed}</Cell>
          <Cell title="Duration">{scan.Duration}</Cell>
          <Cell title="New defects found">{scan.NewDefectsFound}</Cell>
          <Cell title="Outstanding defects found">{scan.OutstandingDefectsFound}</Cell>
          <Cell title="Results page">
            <ExternalLink icon href={scan.URL}>
              Open
            </ExternalLink>
          </Cell>
        </Grid>
        <Defects />
      </div>
    );
  }
};
