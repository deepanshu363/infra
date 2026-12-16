import { Create } from './Actions/Create';
import { CREATE_DOCKER_IMAGE_API } from '../../redux/epics/docker/createImageEpic';
import { Delete } from './Actions/Delete';
import { DELETE_DOCKER_IMAGE_API } from '../../redux/epics/docker/deleteImageEpic';
import { DockerImage } from '../../redux/slices/docker/types';
import { FETCH_DOCKER_IMAGES } from '../../redux/slices/docker';
import { Footer } from './Footer';
import { MemoryTable } from '../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../Auth/NoPermission';
import { Notice } from './Notice';
import { SHOW_EDIT_DOCKER_IMAGE_MODAL } from '../../redux/slices/modals';
import { UPDATE_DOCKER_IMAGE_API } from '../../redux/epics/docker/updateImageEpic';
import { useAppSelector } from '../../hooks/useSelector';
import { useProductRouteParams } from '../../hooks/useRouteParams';

/**
 * This table displays the docker images on a page in the admin section
 * for managing all docker images and a page in the product section
 * for managing the docker images for that product and viewing common images.
 */
export const DockerImages = () => {
  const productId = useAppSelector(state => state.product.id);
  const { product } = useProductRouteParams();
  const action = (image: DockerImage) =>
    SHOW_EDIT_DOCKER_IMAGE_MODAL({
      product,
      productId,
      image,
    });
  return (
    <>
      <NoPermission
        item="docker images"
        apis={[CREATE_DOCKER_IMAGE_API, UPDATE_DOCKER_IMAGE_API, DELETE_DOCKER_IMAGE_API]}
        productId={productId}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <Notice />
      <MemoryTable<DockerImage>
        actions={[<Create />]}
        columns={builder =>
          builder
            .NULLABLE_STRING({ field: 'ProductName', action })
            .STRING({ field: 'Image', action })
            .STRING({ field: 'Labels', action })
            .STRING({ field: 'NodeName', human: 'Node', action })
            .BOOLEAN({ field: 'Is64Bit', human: 'x64', action })
            .VIRTUAL({ render: image => <Delete image={image} /> })
        }
        fetch={FETCH_DOCKER_IMAGES(product)}
        help={true}
        id="docker images"
        selectors={{
          data: state => state.docker.images,
          error: state => state.docker.fetchingImagesError,
          fetching: state => state.docker.fetchingImages,
        }}
      />
      <Footer />
    </>
  );
};
