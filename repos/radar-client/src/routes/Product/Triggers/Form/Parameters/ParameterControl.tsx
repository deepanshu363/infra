import { NameProps } from '../../../../../types/types';
import { SET_TRIGGER_PARAMETER_VALUE } from '../../../../../redux/slices/triggers';
import { useAppSelector } from '../../../../../hooks/useSelector';
import { useDispatch } from 'react-redux';
import { useRef } from 'react';

/**
 * Displays an editable `div` with transparent text and black caret.
 * @see `ParameterValue.tsx`
 *
 * @param props The component props
 * @param props.name The name of the target job parameter
 */
export const ParameterControl = ({ name }: NameProps) => {
  const value = useAppSelector(
    state => state.triggers.trigger.Parameters.find(p => p.Key === name)?.Value ?? '',
  );
  const dispatch = useDispatch();
  const caretColor = useAppSelector(state => (state.theme ? 'white' : 'black'));
  const text = useRef(value);
  return (
    <div
      className="form-control"
      style={{
        backgroundColor: 'transparent',
        caretColor,
        color: 'transparent',
        height: 'unset',
        overflowWrap: 'break-word',
        position: 'relative',
      }}
      spellCheck={false}
      contentEditable={true}
      suppressContentEditableWarning={true}
      onInput={e =>
        dispatch(
          SET_TRIGGER_PARAMETER_VALUE({
            Key: name,
            Value: e.currentTarget.textContent ?? '',
          }),
        )
      }
    >
      {text.current}
    </div>
  );
};
