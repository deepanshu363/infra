import { useAppSelector } from '../../hooks/useSelector';
import { WithLabel } from '../Common/Form/WithLabel';

/**
 * The description of the node type shown under the Node
 * select control in the manage docker image form
 */
export const NodeDescription = () => {
  const description = useAppSelector(
    state => state.docker.nodes.find(node => node.Key === state.docker.image.NodeKey)?.Description,
  );
  if (!description) {
    // The node is not selected in the form
    return null;
  }
  return (
    <WithLabel>
      <small className="text-secondary">{description}</small>
    </WithLabel>
  );
};
