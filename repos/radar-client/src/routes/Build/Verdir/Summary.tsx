import { Cell } from '../Common/Cell';
import { Grid } from '../Common/Grid';
import { useAppSelector } from '../../../hooks/useSelector';
import { valueClassName } from '../../../styles/build';

export const Summary = () => {
  const results = useAppSelector(state => state.build.report.data.VerDirFailures !== null);
  const status = useAppSelector(state => state.build.verdir.data.Status);
  const files = useAppSelector(state => state.build.verdir.data.FilesAnalyzed);
  const failures = useAppSelector(state => state.build.verdir.data.FailureList.length);
  if (!results) {
    return null;
  } else {
    return (
      <Grid style={{ marginBottom: -7 }}>
        <Cell title="Status">
          <span className={valueClassName(status)}>{status}</span>
        </Cell>
        <Cell title="Files analyzed">{files}</Cell>
        <Cell title="Failures">{failures}</Cell>
      </Grid>
    );
  }
};
