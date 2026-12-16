import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';

export const NoScans = () => {
  const scans = useAppSelector(state => state.build.coverage.data.length > 0);
  if (scans) {
    return null;
  } else {
    return (
      <Message variant="info" style={{ margin: 15 }}>
        There are no coverage scans to display.
      </Message>
    );
  }
};
