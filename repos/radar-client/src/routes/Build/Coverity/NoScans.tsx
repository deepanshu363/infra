import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';

export const NoScans = () => {
  const scans = useAppSelector(state => state.build.coverity.data.length > 0);
  if (scans) {
    return null;
  } else {
    return (
      <Message variant="info" style={{ margin: 15 }}>
        There are no coverity scans to display.
      </Message>
    );
  }
};
