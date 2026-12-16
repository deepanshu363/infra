import Markdown from 'react-markdown';
import { DISMISS_BANNER } from '../../../redux/slices/common';
import { Message } from '../Message';
import { useAppSelector } from '../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { WIDTH } from '../../../styles/sizes';

/**
 * This banner is diplayed at the top of any page where the user is authenticated.
 * The message is set via the `RADAR_BANNER` configuration value
 * and the variant via the `RADAR_BANNER_TYPE` configuration value.
 */
export const Banner = () => {
  const dispatch = useDispatch();
  const open = useAppSelector(state => state.common.banner.open);
  const message = useAppSelector(state => state.common.banner.message);
  const variant = useAppSelector(state => state.common.banner.variant);
  if (!open) {
    return null;
  }
  return (
    <div className="border-bottom border-gray" style={{ minWidth: WIDTH.regular }}>
      <Message
        close={true}
        onClick={() => dispatch(DISMISS_BANNER())}
        variant={variant}
        style={{ cursor: 'pointer', margin: 15 }}
      >
        <Markdown>{message}</Markdown>
      </Message>
    </div>
  );
};
