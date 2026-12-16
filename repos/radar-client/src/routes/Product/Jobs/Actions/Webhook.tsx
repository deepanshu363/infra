import { Button } from 'react-bootstrap';
import { Job } from '../../../../redux/slices/jobs/types';
import { MdWebhook } from 'react-icons/md';
import { SHOW_WEBHOOK_URL_MODAL } from '../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';

type WithJobProps = {
  job: Job;
};

/**
 * Button that shows the webhook modal
 */
export const Webhook = ({ job }: WithJobProps) => {
  const dispatch = useDispatch();
  return (
    <Button
      aria-label="webhook"
      variant="primary"
      size="sm"
      style={{ margin: -5 }}
      title="Generate webhook URL"
      onClick={() => dispatch(SHOW_WEBHOOK_URL_MODAL(job.Id))}
    >
      <MdWebhook />
    </Button>
  );
};
