using RadarBackend.Models.Local.Validation;

namespace RadarBackend.Validators.impl
{
    public class CleanedUpRecordValidator : IValidator
    {
        public string Validate(ValidatorModel model)
        {
            if (model.BuildRecord.CleanUpComplete.HasValue && model.BuildRecord.CleanUpComplete.Value == 1)
            {
                return "Cannot promote a cleaned-up build.";
            }
            return string.Empty;
        }
    }
}
