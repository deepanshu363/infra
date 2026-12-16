import { Button } from 'react-bootstrap';
import { DELETE_JOB } from '../../../../redux/slices/jobs';
import { Job } from '../../../../redux/slices/jobs/types';
import { MdDelete } from 'react-icons/md';
import { SHOW_CONFIRMATION_WITH_ACTION_MODAL } from '../../../../redux/slices/modals';
import { useDispatch } from 'react-redux';

type WithJobProps = {
  job: Job;
};

/**
 * Button that shows the delete job confirmation modal
 */
export const Delete = ({ job }: WithJobProps) => {
  const dispatch = useDispatch();
  return (
    <Button
      aria-label="delete"
      variant="danger"
      size="sm"
      style={{ margin: -5 }}
      title="Delete"
      onClick={() =>
        dispatch(
          SHOW_CONFIRMATION_WITH_ACTION_MODAL({
            action: () => dispatch(DELETE_JOB({ Id: job.Id })),
            loading: state => state.jobs.managing,
            message: (
              <>
                You are about to delete job <code>{job.Name}</code>.
              </>
            ),
            title: 'Delete job',
          }),
        )
      }
    >
      <MdDelete />
    </Button>
  );
};
