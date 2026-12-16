import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';

export const NoResults = () => {
  const results = useAppSelector(
    state => Boolean(state.build.report.data.TestingResult) || state.build.tests.data.length > 0,
  );
  if (results) {
    return null;
  } else {
    return (
      <Message variant="info" style={{ margin: 15 }}>
        There are no test results to display.
      </Message>
    );
  }
};
