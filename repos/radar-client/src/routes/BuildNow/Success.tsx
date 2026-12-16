import { ExternalLink } from '../Utility/ExternalLink';
import { Message } from '../Common/Message';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * Displays the url of the successfully triggered job
 */
export const Success = () => {
  const url = useAppSelector(state => state.buildNow.url);
  return (
    <Message variant="success" style={{ margin: 20 }}>
      The{' '}
      <ExternalLink icon href={url}>
        selected job
      </ExternalLink>{' '}
      has been triggered successfully
    </Message>
  );
};
