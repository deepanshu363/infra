import { DELETE_TRIGGER_API } from '../../../redux/epics/triggers/deleteTriggerEpic';
import { IfAllowed } from '../../Auth/IfAllowed';
import { WithChildrenProps } from '../../Utility/WithChildrenProps';

/**
 * The additional row to display in the `thead` of the triggers table
 *
 * @param props The component props
 * @param props.children The children elements to wrap
 */
export const Head = ({ children }: WithChildrenProps) => (
  <>
    <tr>
      <th />
      <th colSpan={4}>Source</th>
      <th colSpan={3}>Target</th>
      <IfAllowed api={DELETE_TRIGGER_API} productId={state => state.product.id}>
        <th />
      </IfAllowed>
    </tr>
    {children}
  </>
);
