namespace RadarBackend.Exceptions.impl
{
    public class BranchMissingException : BadRequestException
    {
        public BranchMissingException(string name)
            : base($"The job '{name}' is a multi branch pipeline. Please provide a branch to trigger.") { }
    }
}
