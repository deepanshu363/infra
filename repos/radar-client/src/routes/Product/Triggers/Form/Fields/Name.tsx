import { SET_TRIGGER_NAME } from '../../../../../redux/slices/triggers';
import { TextControl } from '../../../../Common/Form/TextControl';

export const Name = () => (
  <TextControl
    autoFocus
    name="Name"
    selector={state => state.triggers.trigger.Name}
    set={SET_TRIGGER_NAME}
    required
  />
);
