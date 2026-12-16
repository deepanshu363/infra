using System.ComponentModel.DataAnnotations;

namespace RadarBackend.Models.Local.Bom
{
    public class SymbolTransactionModel
    {
        public required int BuildRecordId { get; set; }

        [Required(AllowEmptyStrings = false)]
        [MaxLength(10, ErrorMessage = "Transaction Id must not be longer than 10 characters")]
        public required string TransactionId { get; set; }
    }
}
