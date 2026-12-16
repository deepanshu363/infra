import { FaFolder, FaFolderOpen, FaRegFolder, FaRegFolderOpen } from 'react-icons/fa';

type NodeIconProps = {
  active: boolean;
  openable: boolean;
  open: boolean;
};

/**
 * The icon to show at the left of a navigation tree node
 *
 * @param props The component props
 * @param props.active Whether the node is active
 * @param props.openable Whether the node has any children
 * @param props.open Whether the node is open
 */
export const NodeIcon = ({ active, openable, open }: NodeIconProps) => {
  if (openable) {
    if (open) {
      return <FaFolderOpen />;
    } else {
      return <FaFolder />;
    }
  } else {
    if (active) {
      return <FaRegFolderOpen />;
    } else {
      return <FaRegFolder />;
    }
  }
};
