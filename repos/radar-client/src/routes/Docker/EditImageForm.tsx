import {
  EMPTY_PRODUCT_NAME,
  SET_DOCKER_IMAGE_BITS,
  SET_DOCKER_IMAGE_IMAGE,
  SET_DOCKER_IMAGE_LABELS,
  SET_DOCKER_IMAGE_NODE,
  SET_DOCKER_IMAGE_PRODUCT,
} from '../../redux/slices/docker';
import { BoolControl } from '../Common/Form/BoolControl';
import { DockerNode } from '../../redux/slices/docker/types';
import { EditModalProps } from '../Modals/types';
import { help } from './Help';
import { NodeDescription } from './NodeDescription';
import { NoPermission } from '../Auth/NoPermission';
import { Product } from '../../redux/slices/launchpad/types';
import { ProxyForm } from '../Common/Form/ProxyForm';
import { SelectControl } from '../Common/Form/SelectControl';
import { ShowIf } from '../Utility/Show';
import { TextControl } from '../Common/Form/TextControl';
import { UPDATE_DOCKER_IMAGE_API } from '../../redux/epics/docker/updateImageEpic';
import { WithDisabled } from '../Common/Form/WithDisabled';
import { WithNodesAndProducts } from './WithNodesAndProducts';

/**
 * Adds a default product to a list of active products.
 * Used when a product is not selected.
 *
 * @param products The list of products to add to
 * @return The new list of products
 */
const withDefault = (products: Product[]): Product[] => [
  {
    Active: true,
    CanKeepNodeOnFailure: false,
    ComponentConfigs: [],
    Components: [],
    GUID: '',
    MaxVMSize: 'small',
    ProductID: 0,
    ProductLongName: 'N/A',
    ProductShortName: EMPTY_PRODUCT_NAME,
    ServerStatus: '',
  },
  ...products.filter(p => Boolean(p.Active)),
];

/**
 * Form for editing a docker image in a modal
 *
 * @param props The component props
 * @param props.operation `'create'` or `'edit'`
 */
export const EditImageForm = ({ operation }: EditModalProps) => (
  <WithNodesAndProducts>
    <ShowIf value={operation === 'edit'}>
      <NoPermission
        item="this docker image"
        apis={[UPDATE_DOCKER_IMAGE_API]}
        productId={state => state.docker.image.ProductId}
        style={{ marginBottom: 15 }}
      />
    </ShowIf>
    <ProxyForm disabled={state => state.docker.managing}>
      <WithDisabled selector={state => Boolean(state.docker.image.ProductId)}>
        <SelectControl
          name="Product"
          help={help.product}
          set={SET_DOCKER_IMAGE_PRODUCT}
          groups={[{ selector: state => withDefault(state.launchpad.products) }]}
          selector={state => state.docker.image.ProductName || EMPTY_PRODUCT_NAME}
          label={(product: Product) => product.ProductLongName}
          value={(product: Product) => product.ProductShortName}
          disabled={operation === 'edit'}
          required
        />
      </WithDisabled>
      <TextControl
        autoFocus
        name="Image"
        help={help.image}
        selector={state => state.docker.image.Image}
        set={SET_DOCKER_IMAGE_IMAGE}
        maxLength={200}
        required
      />
      <TextControl
        name="Labels"
        help={help.labels}
        selector={state => state.docker.image.Labels}
        set={SET_DOCKER_IMAGE_LABELS}
        maxLength={200}
        required
      />
      <SelectControl
        name="Node"
        help={{ content: help.node, style: { top: undefined, bottom: 35 } }}
        set={SET_DOCKER_IMAGE_NODE}
        groups={[{ selector: state => state.docker.nodes }]}
        selector={state => state.docker.image.NodeKey}
        label={(node: DockerNode) => node.Name}
        value={(node: DockerNode) => node.Key}
        required
      />
      <NodeDescription />
      <BoolControl
        help={{ content: help.x64, style: { top: undefined, bottom: 35 } }}
        name="64 bit"
        selector={state => state.docker.image.Is64Bit}
        set={SET_DOCKER_IMAGE_BITS}
      />
    </ProxyForm>
  </WithNodesAndProducts>
);
