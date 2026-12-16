import { ButtonWithLoading } from '../../Common/ButtonWithLoading';
import { CREATE_JOB_API } from '../../../redux/epics/jobs/createJobEpic';
import { EditModalProps } from '../../Modals/types';
import { IfAllowed } from '../../Auth/IfAllowed';
import { UPDATE_JOB_API } from '../../../redux/epics/jobs/updateJobEpic';
import { useFormContext } from '../../Common/Form/hooks/useFormContext';

/**
 * Displays the `OK` button in the footer of the modal dialog for editing jobs
 *
 * @param props The component props
 * @param props.operation `'create'` or `'edit'`
 */
export const SubmitJobForm = ({ operation }: EditModalProps) => {
  const { requestSubmit } = useFormContext();
  const api = operation === 'create' ? CREATE_JOB_API : UPDATE_JOB_API;
  return (
    <IfAllowed api={api} productId={state => state.product.id}>
      <ButtonWithLoading id="ok" onClick={requestSubmit} disabled={state => state.jobs.managing}>
        OK
      </ButtonWithLoading>
    </IfAllowed>
  );
};
