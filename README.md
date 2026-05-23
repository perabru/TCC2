# ⚖️ Balança Bioimpedância TCC

Aplicativo Android desenvolvido em **Kotlin** para leitura de dados corporais utilizando o **Health Connect**, com foco em peso corporal e percentual de gordura.  
O projeto foi criado como parte de um TCC relacionado à integração entre tecnologia, saúde e acompanhamento de dados de bioimpedância.

---

## 📱 Sobre o Projeto

O **Balança Bioimpedância TCC** tem como objetivo acessar informações de saúde armazenadas no **Health Connect** do Android, permitindo que o usuário visualize dados como:

- Peso corporal;
- Percentual de gordura;
- Data da última medição;
- Status da sincronização;
- Quantidade de registros encontrados.

O aplicativo não se conecta diretamente à balança. Ele lê os dados que já foram sincronizados no Health Connect por outros aplicativos compatíveis, como apps de balanças inteligentes ou plataformas de saúde.

---

## 🚀 Tecnologias Utilizadas

- **Kotlin**
- **Android Studio**
- **Health Connect API**
- **View Binding**
- **Coroutines**
- **Material Design / XML Layout**

---

## 🧠 Funcionamento Geral

O fluxo de dados esperado é:

```text
Balança inteligente
        ↓
Aplicativo da balança
        ↓
Health Connect
        ↓
Aplicativo Balança Bioimpedância TCC
