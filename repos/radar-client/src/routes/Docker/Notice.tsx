import { DISMISS_NOTICE } from '../../redux/slices/docker';
import { FakeLink } from '../Utility/FakeLink';
import { Link } from 'wouter';
import { Message } from '../Common/Message';
import { useAppSelector } from '../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useEffect } from 'react';

export const Notice = () => {
  const dispatch = useDispatch();
  const productId = useAppSelector(state => state.product.id);
  const notice = useAppSelector(state => state.docker.notice);
  useEffect(() => {
    return () => {
      // Dismiss the notice when the user navigates away from the page
      dispatch(DISMISS_NOTICE());
    };
  }, [dispatch]);
  if (!productId || !notice) {
    // Don't display any notice on the admin page (where a productId is not set)
    return null;
  }
  return (
    <Message variant="info" style={{ margin: 15, marginBottom: 0 }}>
      The changes are not applied to your server until it is reconfigured. Go to{' '}
      <Link to="/Server">server management</Link> or{' '}
      <FakeLink onClick={() => dispatch(DISMISS_NOTICE())}>dismiss this notice</FakeLink>.
    </Message>
  );
};
