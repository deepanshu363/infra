import { Button } from 'react-bootstrap';
import { DELETE_DOCKER_IMAGE } from '../../../redux/slices/docker';
import { DELETE_DOCKER_IMAGE_API } from '../../../redux/epics/docker/deleteImageEpic';
import { DockerImage } from '../../../redux/slices/docker/types';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MdDelete } from 'react-icons/md';
import { SHOW_CONFIRMATION_WITH_ACTION_MODAL } from '../../../redux/slices/modals';
import { useDispatch } from 'react-redux';

export type DeleteProps = {
  image: DockerImage;
};

/**
 * Delete button shown in the docker image table
 *
 * @param props The component props
 * @param props.image The docker image to delete
 */
export const Delete = ({ image }: DeleteProps) => {
  const dispatch = useDispatch();
  return (
    <IfAllowed api={DELETE_DOCKER_IMAGE_API} productId={image.ProductId}>
      <Button
        aria-label="delete"
        variant="danger"
        size="sm"
        style={{ margin: -5 }}
        onClick={() =>
          dispatch(
            SHOW_CONFIRMATION_WITH_ACTION_MODAL({
              action: () => dispatch(DELETE_DOCKER_IMAGE(image)),
              loading: state => state.docker.managing,
              message: (
                <>
                  You are about to delete docker image <code>{image.Image}</code>
                </>
              ),
              title: 'Delete docker image',
            }),
          )
        }
      >
        <MdDelete />
      </Button>
    </IfAllowed>
  );
};
