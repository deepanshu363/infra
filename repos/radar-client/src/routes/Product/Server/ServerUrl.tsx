import { useAppSelector } from '../../../hooks/useSelector';
import { ExternalLink } from '../../Utility/ExternalLink';

/**
 * Creates a link to the server of the current product
 */
export const ServerUrl = () => {
  const url = useAppSelector(state => state.servers.server.Url);
  if (url) {
    return <ExternalLink href={url} />;
  } else {
    return <>Not available</>;
  }
};
