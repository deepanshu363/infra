import { FaRegLifeRing } from 'react-icons/fa';
import { getConfluenceUrl } from '../../ConfluenceLink';
import { HeaderButton } from '../HeaderButton';
import { OPEN_URL } from '../../../../redux/actions/url';
import { useDispatch } from 'react-redux';

/**
 * Link to confluence that is displays in the
 * top right corner of the application.
 */
export const GetSupport = () => {
  const dispatch = useDispatch();
  return (
    <HeaderButton
      name="support"
      title="Get support"
      onClick={() => dispatch(OPEN_URL(getConfluenceUrl('CONTACT_US')))}
    >
      <FaRegLifeRing style={{ fontSize: 22, margin: 5 }} />
    </HeaderButton>
  );
};
