module br.edu.ifsp.pep {
    requires java.logging;
    requires java.net.http;
    requires javafx.controls;
    requires javafx.fxml;
    requires br.edu.ifsp.pep.protocol;

    exports br.edu.ifsp.pep;
    exports br.edu.ifsp.pep.controller to javafx.fxml;

    opens br.edu.ifsp.pep.controller to javafx.fxml;
    opens br.edu.ifsp.pep.model to com.fasterxml.jackson.databind;
    opens br.edu.ifsp.pep.service to com.fasterxml.jackson.databind;
}
