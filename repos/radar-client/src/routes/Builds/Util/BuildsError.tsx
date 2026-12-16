import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';

export const BuildsError = () => {
  const error = useAppSelector(state => state.builds.error);
  const haveBuilds = useAppSelector(state => !!state.builds.builds);
  if (!haveBuilds && error) {
    return (
      <Message variant="danger" style={{ margin: 15 }}>
        <p>An error occurred while loading the builds.</p>
        <small>{error}</small>
      </Message>
    );
  } else {
    return null;
  }
};
