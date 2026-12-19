package it.gov.pagopa.pu.migration.wf.dto.debtposition;

import it.gov.pagopa.pu.migration.wf.dto.ErrorFileDTO;
import lombok.*;
import lombok.experimental.SuperBuilder;

@EqualsAndHashCode(callSuper = true)
@Data
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
@ToString(callSuper = true)
public class DebtPositionErrorDTO extends ErrorFileDTO {

  private String ipaCode;
  private String iud;
  private Long rowNumber;

  public DebtPositionErrorDTO(String fileName, String ipaCode, String iud, Long rowNumber, String errorCode, String errorMessage) {
    super(fileName, errorCode, errorMessage);
    this.ipaCode = ipaCode;
    this.iud = iud;
    this.rowNumber = rowNumber;
  }

  @Override
  public String[] toCsvRow() {
    return new String[]{
      getFileName(), ipaCode, iud, rowNumber.toString(),
      getErrorCode(), getErrorMessage()
    };
  }
}
