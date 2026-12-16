import { Modal } from '../Common/Modal/Modal';
import { WhitelistForm } from '../Launchpad/FileWhitelistForm';
import { useAppSelector } from '../../hooks/useSelector';

/**
 * Modal dialog for editing files to whitelist
 *
 */
export const EditWhitelistingExclusionsModal = () => {
  const show = useAppSelector(state => state.modals.editFileWhitelist);
  if (!show) {
    return null;
  }

  return (
    <Modal title={'Files To be Whitelisted'}>
      <WhitelistForm />
    </Modal>
  );
};
