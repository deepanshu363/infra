using RadarBackend.Models.Entities;

namespace RadarBackend.Models.Output.Build
{
    public class BuildStepDto : Dto<int>
    {
        public int BuildStepId { get; set; }
        public string StepName { get; set; }
        public string StepResult { get; set; }
        public DateTime TimeStamp { get; set; }

        public override int Identity() => BuildStepId;

        public static BuildStepDto Create(BuildStep step) =>
            new BuildStepDto
            {
                BuildStepId = step.BuildStepId,
                StepName = step.StepName,
                StepResult = step.StepResult,
                TimeStamp = step.TimeStamp,
            };
    };
}
