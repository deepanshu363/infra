import { Badge } from '../../Utility/Badge';
import { VmSize } from '../../../redux/slices/launchpad/types';
import { VM_SIZE_STYLES } from '../../../redux/slices/servers/constants';

type ServerSizeBadgeProps = {
  size: VmSize;
};

/**
 * Show the different VM sizes
 * @param props The component props
 * @param props.size The size of the server
 */
export const ServerSizeBadge = ({ size }: ServerSizeBadgeProps) => {
  return (
    <Badge type={VM_SIZE_STYLES[size]} style={{ fontSize: 11, padding: '2px 4px' }}>
      {size}
    </Badge>
  );
};
