import { useDispatch } from 'react-redux';
import { BooleanParameterProps } from '../../../../Common/Parameters/types';
import { UPDATE_PARAMETER } from '../../../../../redux/slices/webhook';

export const BooleanControl = ({ parameter }: BooleanParameterProps) => {
  const dispatch = useDispatch();
  return (
    <label>
      <input
        type="checkbox"
        style={{ marginTop: 8 }}
        checked={parameter.value === 'true'}
        onChange={e =>
          dispatch(UPDATE_PARAMETER({ name: parameter.name, value: String(e.target.checked) }))
        }
      />
    </label>
  );
};
