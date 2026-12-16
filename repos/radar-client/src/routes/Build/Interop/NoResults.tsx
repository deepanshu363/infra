import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';

export const NoResults = () => {
  const results = useAppSelector(
    state =>
      Boolean(state.build.report.data.InterTestOpResult) || state.build.interop.data.length > 0,
  );
  if (results) {
    return null;
  } else {
    return (
      <Message variant="info" style={{ margin: 15 }}>
        There are no interop results to display.
      </Message>
    );
  }
};
