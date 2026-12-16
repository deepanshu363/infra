import { Button } from 'react-bootstrap';
import { Job } from '../../../../redux/slices/jobs/types';
import { OPEN_URL } from '../../../../redux/actions/url';
import { useDispatch } from 'react-redux';
import { VscLinkExternal } from 'react-icons/vsc';

type WithJobProps = {
  job: Job;
};

/**
 * Button to open the job in a new tab
 */
export const Link = ({ job }: WithJobProps) => {
  const dispatch = useDispatch();
  return (
    <Button
      aria-label="link"
      variant="secondary"
      size="sm"
      style={{ margin: -5 }}
      title="Open in another tab"
      onClick={() => dispatch(OPEN_URL(job.Url))}
    >
      <VscLinkExternal />
    </Button>
  );
};
