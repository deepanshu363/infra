import { ButtonWithLoading } from '../Common/ButtonWithLoading';
import { CREATE_DOCKER_IMAGE_API } from '../../redux/epics/docker/createImageEpic';
import { EditModalProps } from '../Modals/types';
import { IfAllowed } from '../Auth/IfAllowed';
import { UPDATE_DOCKER_IMAGE_API } from '../../redux/epics/docker/updateImageEpic';
import { useFormContext } from '../Common/Form/hooks/useFormContext';

/**
 * Displays the `OK` button in the footer of the modal dialog for editing docker images
 *
 * @param props The component props
 * @param props.operation `'create'` or `'edit'`
 */
export const SubmitDockerForm = ({ operation }: EditModalProps) => {
  const { requestSubmit } = useFormContext();
  const api = operation === 'create' ? CREATE_DOCKER_IMAGE_API : UPDATE_DOCKER_IMAGE_API;
  return (
    <IfAllowed api={api} productId={state => state.docker.image.ProductId}>
      <ButtonWithLoading id="ok" onClick={requestSubmit} disabled={state => state.docker.managing}>
        OK
      </ButtonWithLoading>
    </IfAllowed>
  );
};
