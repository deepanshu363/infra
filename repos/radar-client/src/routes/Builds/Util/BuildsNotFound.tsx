import { Message } from '../../Common/Message';
import { useAppSelector } from '../../../hooks/useSelector';

export const BuildsNotFound = () => {
  const fetching = useAppSelector(state => state.builds.fetching);
  const error = useAppSelector(state => state.builds.error);
  const haveBuilds = useAppSelector(state => !!state.builds.builds);
  if (!haveBuilds && !fetching && !error) {
    return (
      <Message variant="info" style={{ margin: 15 }}>
        There are no builds to display.
      </Message>
    );
  } else {
    return null;
  }
};
