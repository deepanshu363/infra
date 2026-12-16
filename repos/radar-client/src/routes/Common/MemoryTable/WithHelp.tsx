import { InputGroup } from 'react-bootstrap';
import { WithChildrenProps } from '../../Utility/WithChildrenProps';
import { useTableContext } from './hooks/useTableContext';

export const WithHelp = ({ children }: WithChildrenProps) => {
  const { help } = useTableContext();
  if (help) {
    return <InputGroup>{children}</InputGroup>;
  } else {
    return <>{children}</>;
  }
};
