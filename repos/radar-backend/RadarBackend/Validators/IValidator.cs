using RadarBackend.Models.Local.Validation;

namespace RadarBackend.Validators
{
    public interface IValidator
    {
        string Validate(ValidatorModel model);
    }
}
