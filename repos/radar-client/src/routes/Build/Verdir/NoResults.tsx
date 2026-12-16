import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';

export const NoResults = () => {
  const results = useAppSelector(
    state =>
      state.build.report.data.VerDirFailures !== null ||
      state.build.verdir.data.FailureList.length > 0,
  );
  if (results) {
    return null;
  } else {
    return (
      <Message variant="info" style={{ margin: 15 }}>
        There are no verdir results to display.
      </Message>
    );
  }
};
