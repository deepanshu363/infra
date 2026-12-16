import { Modal } from '../Common/Modal/Modal';
import { useAppSelector } from '../../hooks/useSelector';
import { Webhook } from '../Product/Jobs/Webhook';

export const WebhookUrlModal = () => {
  const props = useAppSelector(state => state.modals.webhookUrl);
  if (!props) {
    return null;
  }
  return (
    <Modal title="Webhook URL" width={720}>
      <Webhook />
    </Modal>
  );
};
