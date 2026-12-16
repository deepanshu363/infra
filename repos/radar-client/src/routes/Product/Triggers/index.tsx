import { ColoredMilestone } from '../../Build/Common/ColoredMilestone';
import { Create } from './Actions/Create';
import { CREATE_TRIGGER_API } from '../../../redux/epics/triggers/createTriggerEpic';
import { Delete } from './Actions/Delete';
import { DELETE_TRIGGER_API } from '../../../redux/epics/triggers/deleteTriggerEpic';
import { FETCH_TRIGGERS } from '../../../redux/slices/triggers';
import { Footer } from './Footer';
import { Head } from './Head';
import { IfAllowed } from '../../Auth/IfAllowed';
import { MemoryTable } from '../../Common/MemoryTable/MemoryTable';
import { NoPermission } from '../../Auth/NoPermission';
import { SHOW_EDIT_TRIGGER_MODAL } from '../../../redux/slices/modals';
import { Trigger } from '../../../redux/slices/triggers/types';
import { UPDATE_TRIGGER_API } from '../../../redux/epics/triggers/updateTriggerEpic';
import { useAppSelector } from '../../../hooks/useSelector';
import { usePermission } from '../../../hooks/usePermissions';

const action = (trigger: Trigger) => SHOW_EDIT_TRIGGER_MODAL(trigger.Id);

/**
 * Displays the table with triggers
 */
export const Triggers = () => {
  const productId = useAppSelector(state => state.product.id);
  const unless = !usePermission(DELETE_TRIGGER_API, productId);
  return (
    <div>
      <NoPermission
        item="triggers"
        apis={[CREATE_TRIGGER_API, UPDATE_TRIGGER_API, DELETE_TRIGGER_API]}
        productId={productId}
        style={{ margin: 15, marginBottom: 0 }}
      />
      <MemoryTable<Trigger>
        id="triggers"
        fetch={FETCH_TRIGGERS(productId)}
        help={true}
        head={Head}
        actions={[
          <IfAllowed api={CREATE_TRIGGER_API} productId={productId}>
            <Create />
          </IfAllowed>,
        ]}
        columns={builder =>
          builder
            .STRING({ field: 'Name', action })
            .STRING({ field: 'SourceProductName', human: 'Product', action })
            .STRING({
              field: 'SourceConfigName',
              human: 'Source Component',
              long: 'source',
              header: 'Component',
              action,
            })
            .NULLABLE_STRING(
              { field: 'SourceComponentName', human: 'Version', action },
              'ANY VERSION',
            )
            .STRING({
              field: 'SourceMilestoneName',
              human: 'Milestone',
              render: trigger => <ColoredMilestone>{trigger.SourceMilestoneName}</ColoredMilestone>,
              action,
            })
            .STRING({
              field: 'TargetConfigName',
              human: 'Target Component',
              long: 'target',
              header: 'Component',
              action,
            })
            .STRING({ field: 'TargetJobName', human: 'Job', action })
            .NULLABLE_STRING({ field: 'TargetBranch', human: 'Branch', action })
            .VIRTUAL({
              render: trigger => <Delete trigger={trigger} />,
              unless,
            })
        }
        selectors={{
          data: state => state.triggers.triggers,
          error: state => state.triggers.fetchingTriggersError,
          fetching: state => state.triggers.fetchingTriggers,
        }}
      />
      <Footer />
    </div>
  );
};
