import { ActionsInfo } from './ActionsInfo';
import { FormEvent } from 'react';
import { ProxyForm } from '../../Common/Form/ProxyForm';
import { MilestoneWithActions } from '../../../redux/slices/build/types';
import { Section } from '../Common/Section';
import { SelectControl } from '../../Common/Form/SelectControl';
import {
  SET_UPDATE_MILESTONE_COMMENT,
  SET_UPDATE_MILESTONE_CUSTOM_TAG,
  SET_UPDATE_MILESTONE_VALUE,
  UPDATE_MILESTONE,
} from '../../../redux/slices/build';
import { ShowIf } from '../../Utility/Show';
import { SubmitControl } from '../../Common/Form/SubmitControl';
import { TagGithubControl } from './TagGithubControl';
import { TextControl } from '../../Common/Form/TextControl';
import { UPDATE_MILESTONE_API } from '../../../redux/epics/build/updateMilestoneEpic';
import { useDispatch } from 'react-redux';
import { WithFormContext } from '../../Common/Form/WithFormContext';
import { WithLoading } from '../../Utility/WithLoading';

export const UpdateMilestone = () => {
  const dispatch = useDispatch();
  const onSubmit = (e: FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    dispatch(UPDATE_MILESTONE());
  };
  return (
    <Section title="Update milestone">
      <WithLoading
        what="milestones"
        selector={state => state.build.milestones.fetching}
        error={state => state.build.milestones.error}
      >
        <WithFormContext onSubmit={onSubmit}>
          <ProxyForm
            disabled={state => state.build.updatingMilestone}
            style={{ margin: '7px 15px' }}
          >
            <SelectControl
              mode="Select"
              name="New milestone"
              set={SET_UPDATE_MILESTONE_VALUE}
              groups={[{ selector: state => state.build.milestones.data }]}
              selector={state => String(state.build.milestoneForm.BuildMilestone)}
              label={(t: MilestoneWithActions) => t.BuildMilestoneName}
              value={(t: MilestoneWithActions) => t.BuildMilestoneName}
              required
            />
            <TextControl
              name="Comment"
              placeholder="Maximum comment length is 500 characters"
              selector={state => state.build.milestoneForm.Comment ?? ''}
              set={SET_UPDATE_MILESTONE_COMMENT}
              maxLength={500}
              rows={3}
              required
            />
            <TagGithubControl />
            <ShowIf value={state => state.build.milestoneForm.TagGithub}>
              <TextControl
                name="Custom tag"
                placeholder="Optional value for the git tag"
                selector={state => state.build.milestoneForm.CustomTag}
                set={SET_UPDATE_MILESTONE_CUSTOM_TAG}
                maxLength={255}
                required={false}
              />
            </ShowIf>
            <ActionsInfo />
            <SubmitControl
              api={UPDATE_MILESTONE_API}
              item="build"
              loading={state => state.build.updatingMilestone}
              productId={state => state.build.report.data.ProductId}
            />
          </ProxyForm>
        </WithFormContext>
      </WithLoading>
    </Section>
  );
};
